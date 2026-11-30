package nl.drlotte.app.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.drlotte.app.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** What the update banner shows. */
sealed interface UpdateState {
    data object None : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    /** Android must first allow Dr. Lotte to install apps. */
    data class NeedsPermission(val info: UpdateInfo) : UpdateState
    /** [progress] 0..1, or null while the size is unknown. */
    data class Downloading(val info: UpdateInfo, val progress: Float?) : UpdateState
    /** Downloaded; the installer was opened (again with [Updater.install]). */
    data class Ready(val info: UpdateInfo, val apk: File) : UpdateState
    data class Failed(val info: UpdateInfo) : UpdateState
}

/**
 * In-app update from GitHub Releases: checks once per app start, offers a strictly newer release with an
 * APK, downloads it into the app's cache and opens Android's installer. Android only installs it over the
 * current app when it is signed with the same key.
 */
object Updater {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.None)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val checked = AtomicBoolean(false)
    private var download: Job? = null
    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("drlotte_update", Context.MODE_PRIVATE)
    private fun dir(ctx: Context) = File(ctx.cacheDir, "updates")

    /** On app start, in the background; at most once per process. */
    fun checkOnStart(ctx: Context) {
        if (!checked.compareAndSet(false, true)) return
        val app = ctx.applicationContext
        scope.launch { check(app) }
    }

    /** Looks for a newer release; on any failure the state stays [UpdateState.None]. */
    suspend fun check(ctx: Context, client: OkHttpClient = http, currentVersion: String = BuildConfig.VERSION_NAME): UpdateInfo? {
        cleanUp(ctx, keep = null)
        val info = UpdateChecker.fetchLatest(client, currentVersion) ?: return null
        val p = prefs(ctx)
        if (!UpdateChecker.shouldOffer(info, p.getString("later_version", null), p.getLong("later_at", 0), System.currentTimeMillis())) return null
        if (_state.value == UpdateState.None) _state.value = UpdateState.Available(info)
        return info
    }

    /** "Later": hide the banner; this version comes back after a day. */
    fun later(ctx: Context) {
        val info = infoOf(_state.value) ?: return
        download?.cancel()
        prefs(ctx).edit().putString("later_version", info.version).putLong("later_at", System.currentTimeMillis()).apply()
        _state.value = UpdateState.None
    }

    /** "Nu bijwerken": ask for the install permission if needed, otherwise download and install. */
    fun updateNow(ctx: Context) {
        val info = infoOf(_state.value) ?: return
        if (!ctx.packageManager.canRequestPackageInstalls()) { _state.value = UpdateState.NeedsPermission(info); return }
        val ready = _state.value as? UpdateState.Ready
        if (ready != null && ready.apk.exists()) { install(ctx, ready.apk); return }
        val app = ctx.applicationContext
        download?.cancel()
        download = scope.launch { downloadAndInstall(app, info) }
    }

    /** Opens the system screen where the user allows Dr. Lotte to install apps. */
    fun openPermissionSettings(ctx: Context) {
        val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }
    }

    /** Back from the settings screen: continue when the permission was given. */
    fun onResume(ctx: Context) {
        val s = _state.value as? UpdateState.NeedsPermission ?: return
        if (ctx.packageManager.canRequestPackageInstalls()) { _state.value = UpdateState.Available(s.info); updateNow(ctx) }
    }

    /** Downloads the APK into the cache with progress, then opens the installer. */
    suspend fun downloadAndInstall(ctx: Context, info: UpdateInfo, client: OkHttpClient = http): File? {
        _state.value = UpdateState.Downloading(info, null)
        val apk = withContext(Dispatchers.IO) {
            runCatching {
                val d = dir(ctx).apply { mkdirs() }
                val target = File(d, "dr-lotte-${info.version}.apk")
                val part = File(d, target.name + ".part")
                client.newCall(Request.Builder().url(info.apkUrl).build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val body = resp.body ?: return@runCatching null
                    val total = body.contentLength().takeIf { it > 0 } ?: info.sizeBytes.takeIf { it > 0 }
                    var done = 0L
                    var shown = -1
                    body.byteStream().use { input ->
                        part.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (isActive) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                done += n
                                val pct = total?.let { (done * 100 / it).toInt().coerceIn(0, 100) } ?: -1
                                if (pct != shown) { shown = pct; progress(info, total?.let { done.toFloat() / it }) }
                            }
                        }
                    }
                    if (!isActive || (info.sizeBytes > 0 && done != info.sizeBytes)) { part.delete(); return@runCatching null }
                    cleanUp(ctx, keep = part)
                    if (!part.renameTo(target)) return@runCatching null
                    target
                }
            }.getOrNull()
        }
        if (_state.value !is UpdateState.Downloading) return null // "Later" was tapped meanwhile
        if (apk == null) { _state.value = UpdateState.Failed(info); return null }
        _state.value = UpdateState.Ready(info, apk)
        install(ctx, apk)
        return apk
    }

    /** Progress only while still downloading, so "Later" during a download really hides the banner. */
    private fun progress(info: UpdateInfo, p: Float?) {
        val s = _state.value
        if (s is UpdateState.Downloading && s.info == info) _state.value = UpdateState.Downloading(info, p)
    }

    /** Opens Android's own installer for the downloaded APK. */
    fun install(ctx: Context, apk: File) {
        try {
            ctx.startActivity(installIntent(ctx, apk))
        } catch (e: ActivityNotFoundException) {
            infoOf(_state.value)?.let { _state.value = UpdateState.Failed(it) }
        } catch (e: IllegalArgumentException) {
            infoOf(_state.value)?.let { _state.value = UpdateState.Failed(it) }
        }
    }

    fun installIntent(ctx: Context, apk: File): Intent {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apk)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Removes downloaded APKs (all of them, or all but [keep]). */
    private fun cleanUp(ctx: Context, keep: File?) {
        dir(ctx).listFiles()?.filter { it != keep }?.forEach { it.delete() }
    }

    private fun infoOf(s: UpdateState): UpdateInfo? = when (s) {
        UpdateState.None -> null
        is UpdateState.Available -> s.info
        is UpdateState.NeedsPermission -> s.info
        is UpdateState.Downloading -> s.info
        is UpdateState.Ready -> s.info
        is UpdateState.Failed -> s.info
    }

    /** For tests and previews. */
    internal fun setState(s: UpdateState) { _state.value = s }
    internal fun resetForTest() { download?.cancel(); checked.set(false); _state.value = UpdateState.None }
}
