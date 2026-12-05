package app.myownware.perseid.core.update

import android.content.SharedPreferences
import com.fasterxml.jackson.databind.ObjectMapper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class AppUpdatesTest {
    private val release = AppRelease("1.2.0", "$DOWNLOADS/v1.2.0/perseid-v1.2.0-arm64.apk", "$REPO/releases/tag/v1.2.0")

    @Test
    fun newerVersionsCompareEachNumberAndIgnoreSuffixes() {
        assertTrue(isNewerVersion("1.10.0", "1.9.3"))
        assertTrue(isNewerVersion("1.0.0", "0.0.0-dev"))
        assertFalse(isNewerVersion("1.1.0", "1.1.0"))
        assertFalse(isNewerVersion("1.0.9", "1.1.0"))
        assertFalse(isNewerVersion("latest", "1.1.0"))
    }

    @Test
    fun releaseNeedsAStableTagAndItsOwnArm64Apk() {
        val json = """{"tag_name":"v1.2.0","html_url":"$REPO/releases/tag/v1.2.0","body":"long notes",
            "assets":[{"browser_download_url":"$DOWNLOADS/v1.2.0/perseid-v1.2.0-arm64.apk.sha256"},
            {"browser_download_url":"$DOWNLOADS/v1.2.0/perseid-v1.2.0-arm64.apk"}]}"""
        assertEquals(release, parseAppRelease(ObjectMapper().readTree(json)))
        val foreign = json.replace("$DOWNLOADS/v1.2.0/perseid-v1.2.0-arm64.apk\"", "https://example.com/x-arm64.apk\"")
        assertNull(parseAppRelease(ObjectMapper().readTree(foreign)))
        assertNull(parseAppRelease(ObjectMapper().readTree(json.replace("v1.2.0\",\"html", "v1.2.0-rc1\",\"html"))))
    }

    @Test
    fun automaticCheckIsOffByDefaultAndRunsAtMostOnceADay() =
        runBlocking {
            var now = 0L
            var calls = 0
            val updates = AppUpdates(preferences(), "1.1.0", { release.also { calls++ } }, { now })
            updates.checkIfDue()
            assertEquals(0, calls)
            updates.setAutomatic(true)
            now = DAY
            updates.checkIfDue()
            now += DAY - 1
            updates.checkIfDue()
            assertEquals(1, calls)
            assertEquals(release, updates.state.value.banner)
        }

    @Test
    fun laterHidesTheBannerUntilAnotherVersion() =
        runBlocking {
            val storage = preferences()
            val updates = AppUpdates(storage, "1.1.0", { release })
            updates.check()
            updates.dismiss("1.2.0")
            assertNull(updates.state.value.banner)
            assertEquals(release, AppUpdates(storage, "1.1.0").state.value.available)
            assertNull(AppUpdates(storage, "1.2.0").state.value.available)
        }

    @Test
    fun aFailedAutomaticCheckStaysQuiet() =
        runBlocking {
            val updates = AppUpdates(preferences(), "1.1.0", { throw IOException() }, { DAY })
            updates.setAutomatic(true)
            updates.checkIfDue()
            assertNull(updates.state.value.banner)
        }

    private fun preferences(): SharedPreferences {
        val values = mutableMapOf<String, Any?>()
        val editor =
            fake<SharedPreferences.Editor> { proxy, name, args ->
                when (name) {
                    "putString", "putLong", "putBoolean" -> proxy.also { values[args[0] as String] = args[1] }
                    "apply" -> null
                    else -> error(name)
                }
            }
        return fake { _, name, args ->
            when (name) {
                "edit" -> editor
                "getString", "getLong", "getBoolean" -> values[args[0] as String] ?: args[1]
                else -> error(name)
            }
        }
    }

    private inline fun <reified T> fake(crossinline answer: (Any, String, Array<Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { proxy, method, args ->
            answer(proxy, method.name, args ?: emptyArray())
        } as T

    private companion object {
        const val REPO = "https://github.com/MyOwnware/perseid"
        const val DOWNLOADS = "$REPO/releases/download"
        const val DAY = 24L * 60 * 60 * 1000
    }
}
