package nl.drlotte.app.update

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UpdateCheckerTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val apkUrl = "https://github.com/frensv-cmd/dr-lotte/releases/download/v3.3.0/dr-lotte-v3.3.0.apk"

    private fun release(tag: String, assets: String = """[{"name":"dr-lotte-v3.3.0.apk","size":4,"browser_download_url":"$apkUrl"}]""", extra: String = "") =
        """{"tag_name":"$tag","name":"Dr. Lotte","draft":false,"prerelease":false$extra,"assets":$assets}"""

    /** An OkHttp client whose every call is answered by [answer] (no real network). */
    private fun client(answer: (Interceptor.Chain) -> Response) = OkHttpClient.Builder().addInterceptor(Interceptor { answer(it) }).build()
    private fun ok(chain: Interceptor.Chain, body: String, code: Int = 200) = Response.Builder().request(chain.request())
        .protocol(Protocol.HTTP_1_1).code(code).message("x").body(body.toResponseBody("application/json".toMediaType())).build()

    @Before fun reset() {
        Updater.resetForTest()
        app.getSharedPreferences("drlotte_update", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After fun clean() = Updater.resetForTest()

    @Test fun comparesVersionsNumerically() {
        assertEquals(AppVersion(3, 3, 0), AppVersion.parse("v3.3.0"))
        assertEquals(AppVersion(3, 1, 1), AppVersion.parse("dr-lotte-3.1.1"))
        assertEquals(AppVersion(3, 2, 0), AppVersion.parse("3.2"))
        assertTrue(AppVersion.parse("3.3.0")!! > AppVersion.parse("3.2.0")!!)
        assertTrue(AppVersion.parse("3.10.0")!! > AppVersion.parse("3.9.9")!!)
        assertEquals(0, AppVersion.parse("v3.2.0")!!.compareTo(AppVersion.parse("3.2.0")!!))
        assertNull(AppVersion.parse("nieuw"))
        assertNull(AppVersion.parse(null))
    }

    @Test fun offersOnlyAStrictlyNewerReleaseWithAnApk() {
        val info = UpdateChecker.parseRelease(release("v3.3.0"), "3.2.0")
        assertEquals(UpdateInfo("3.3.0", "v3.3.0", "dr-lotte-v3.3.0.apk", apkUrl, 4), info)
        assertNull("zelfde versie", UpdateChecker.parseRelease(release("v3.2.0"), "3.2.0"))
        assertNull("oudere versie", UpdateChecker.parseRelease(release("v3.1.1"), "3.2.0"))
        assertNull("geen apk", UpdateChecker.parseRelease(release("v3.3.0", """[{"name":"notes.txt","browser_download_url":"https://github.com/frensv-cmd/dr-lotte/releases/download/v3.3.0/notes.txt"}]"""), "3.2.0"))
        assertNull("geen assets", UpdateChecker.parseRelease(release("v3.3.0", "[]"), "3.2.0"))
        assertNull("apk van elders", UpdateChecker.parseRelease(release("v3.3.0", """[{"name":"x.apk","browser_download_url":"https://example.com/x.apk"}]"""), "3.2.0"))
        assertNull("http", UpdateChecker.parseRelease(release("v3.3.0", """[{"name":"x.apk","browser_download_url":"http://github.com/frensv-cmd/dr-lotte/releases/download/v3.3.0/x.apk"}]"""), "3.2.0"))
        assertNull("prerelease", UpdateChecker.parseRelease(release("v3.3.0").replace("\"prerelease\":false", "\"prerelease\":true"), "3.2.0"))
        assertNull("kapotte json", UpdateChecker.parseRelease("{\"tag_name\":", "3.2.0"))
        assertNull("geen tag", UpdateChecker.parseRelease("""{"assets":[]}""", "3.2.0"))
    }

    @Test fun networkProblemsGiveNothing() = runBlocking {
        assertNull("geen internet", UpdateChecker.fetchLatest(client { throw IOException("offline") }, "3.2.0"))
        assertNull("rate limit", UpdateChecker.fetchLatest(client { ok(it, """{"message":"API rate limit exceeded"}""", 403) }, "3.2.0"))
        assertNull("geen release", UpdateChecker.fetchLatest(client { ok(it, """{"message":"Not Found"}""", 404) }, "3.2.0"))
        assertNull("rommel", UpdateChecker.fetchLatest(client { ok(it, "<html>") }, "3.2.0"))
        assertNotNull(UpdateChecker.fetchLatest(client { ok(it, release("v3.3.0")) }, "3.2.0"))
    }

    @Test fun startupCheckShowsTheBannerOnlyForANewerRelease() = runBlocking {
        assertNull(Updater.check(app, client { throw IOException("offline") }, "3.2.0"))
        assertEquals(UpdateState.None, Updater.state.value)
        assertNull(Updater.check(app, client { ok(it, release("v3.2.0")) }, "3.2.0"))
        assertEquals(UpdateState.None, Updater.state.value)
        Updater.check(app, client { ok(it, release("v3.3.0")) }, "3.2.0")
        assertTrue(Updater.state.value is UpdateState.Available)
    }

    @Test fun laterHidesThisVersionForADay() = runBlocking {
        Updater.check(app, client { ok(it, release("v3.3.0")) }, "3.2.0")
        Updater.later(app)
        assertEquals(UpdateState.None, Updater.state.value)
        assertNull(Updater.check(app, client { ok(it, release("v3.3.0")) }, "3.2.0"))
        assertEquals(UpdateState.None, Updater.state.value)
        val info = UpdateChecker.parseRelease(release("v3.3.0"), "3.2.0")!!
        val day = UpdateChecker.SNOOZE_MS
        assertFalse(UpdateChecker.shouldOffer(info, "3.3.0", 1_000, 1_000 + day - 1))
        assertTrue(UpdateChecker.shouldOffer(info, "3.3.0", 1_000, 1_000 + day))
        assertTrue("nieuwere versie na Later", UpdateChecker.shouldOffer(info, "3.2.5", 1_000, 2_000))
    }

    @Test fun asksForTheInstallPermissionFirst() = runBlocking {
        shadowOf(app.packageManager).setCanRequestPackageInstalls(false)
        Updater.check(app, client { ok(it, release("v3.3.0")) }, "3.2.0")
        Updater.updateNow(app)
        assertTrue(Updater.state.value is UpdateState.NeedsPermission)
        Updater.openPermissionSettings(app)
        val i = shadowOf(app).nextStartedActivity
        assertEquals(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, i.action)
        assertEquals("package:nl.drlotte.app", i.dataString)
    }

    @Test fun downloadsIntoTheCacheAndOpensTheInstaller() = runBlocking {
        val info = UpdateChecker.parseRelease(release("v3.3.0"), "3.2.0")!!
        Updater.setState(UpdateState.Available(info))
        val apk = Updater.downloadAndInstall(app, info, client { chain ->
            assertEquals(apkUrl, chain.request().url.toString())
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(byteArrayOf(1, 2, 3, 4).toResponseBody("application/vnd.android.package-archive".toMediaType())).build()
        })!!
        assertEquals(4L, apk.length())
        assertEquals("updates", apk.parentFile!!.name)
        assertTrue(Updater.state.value is UpdateState.Ready)
        val i = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, i.action)
        assertEquals("application/vnd.android.package-archive", i.type)
        assertEquals("content", i.data!!.scheme)
        assertEquals("nl.drlotte.app.fileprovider", i.data!!.authority)
        assertTrue(i.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test fun failedOrIncompleteDownloadShowsRetry() = runBlocking {
        val info = UpdateChecker.parseRelease(release("v3.3.0"), "3.2.0")!!
        Updater.setState(UpdateState.Available(info))
        assertNull(Updater.downloadAndInstall(app, info, client { throw IOException("weg") }))
        assertTrue(Updater.state.value is UpdateState.Failed)
        Updater.setState(UpdateState.Available(info))
        assertNull("te kort", Updater.downloadAndInstall(app, info, client { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(byteArrayOf(1, 2).toResponseBody(null)).build()
        }))
        assertTrue(Updater.state.value is UpdateState.Failed)
        assertNull(shadowOf(app).nextStartedActivity)
    }
}
