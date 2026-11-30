package nl.drlotte.app.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI

/** major.minor.patch, compared numerically ("3.10.0" is newer than "3.9.9"). */
data class AppVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion) = compareValuesBy(this, other, { it.major }, { it.minor }, { it.patch })
    override fun toString() = "$major.$minor.$patch"

    companion object {
        private val NUMBERS = Regex("""(\d+)(?:\.(\d+))?(?:\.(\d+))?""")

        /** "v3.3.0", "3.3", "dr-lotte-3.1.1" → the first version number in the text; null if there is none. */
        fun parse(text: String?): AppVersion? {
            val m = NUMBERS.find(text?.trim()?.removePrefix("v")?.removePrefix("V") ?: return null) ?: return null
            fun part(i: Int) = m.groupValues[i].ifEmpty { "0" }.toIntOrNull()
            return AppVersion(part(1) ?: return null, part(2) ?: return null, part(3) ?: return null)
        }
    }
}

/** A newer release on GitHub with an APK attached. */
data class UpdateInfo(val version: String, val tag: String, val apkName: String, val apkUrl: String, val sizeBytes: Long)

/**
 * Reads the latest GitHub release of this app. Everything that can go wrong (no internet, rate limit,
 * no release, odd JSON) gives null: the app then simply shows nothing.
 */
object UpdateChecker {
    const val REPO = "frensv-cmd/dr-lotte"
    const val LATEST_URL = "https://api.github.com/repos/$REPO/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }

    /** Only APKs attached to a release of this repository are downloaded. */
    fun isTrustedApkUrl(url: String?): Boolean = runCatching {
        val u = URI(url ?: return false)
        u.scheme == "https" && u.host == "github.com" && u.path.startsWith("/$REPO/releases/download/") && u.path.endsWith(".apk", ignoreCase = true)
    }.getOrDefault(false)

    /** The update to offer for this release JSON, or null when it is not strictly newer or has no APK. */
    fun parseRelease(body: String, currentVersion: String): UpdateInfo? = runCatching {
        val r = json.parseToJsonElement(body).jsonObject
        if (r.bool("draft") == true || r.bool("prerelease") == true) return null
        val tag = r.str("tag_name") ?: return null
        val remote = AppVersion.parse(tag) ?: return null
        val current = AppVersion.parse(currentVersion) ?: return null
        if (remote <= current) return null
        val apk = r["assets"]?.jsonArray?.map { it.jsonObject }?.firstOrNull { a ->
            a.str("name").orEmpty().endsWith(".apk", ignoreCase = true) && isTrustedApkUrl(a.str("browser_download_url"))
        } ?: return null
        UpdateInfo(remote.toString(), tag, apk.str("name")!!, apk.str("browser_download_url")!!, apk["size"]?.jsonPrimitive?.longOrNull ?: 0L)
    }.getOrNull()

    /** Asks GitHub for the latest release, off the main thread. */
    suspend fun fetchLatest(client: OkHttpClient, currentVersion: String, url: String = LATEST_URL): UpdateInfo? =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) null else resp.body?.string()?.let { parseRelease(it, currentVersion) }
                }
            }.getOrNull()
        }

    /** After "Later", the same version is offered again only after a day. */
    fun shouldOffer(info: UpdateInfo, laterVersion: String?, laterAt: Long, now: Long): Boolean =
        !(laterVersion == info.version && now - laterAt in 0 until SNOOZE_MS)

    const val SNOOZE_MS = 24L * 3600 * 1000

    private fun JsonObject.str(k: String) = this[k]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
    private fun JsonObject.bool(k: String) = this[k]?.let { runCatching { it.jsonPrimitive.booleanOrNull }.getOrNull() }
}
