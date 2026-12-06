package app.myownware.perseid

import androidx.test.platform.app.InstrumentationRegistry
import app.myownware.perseid.core.engine.EngineProblem
import app.myownware.perseid.core.engine.EngineUpdateFailure
import app.myownware.perseid.core.engine.verifyEngineArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class EngineArchiveTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun readsTheVersionOfARealReleaseOnAndroid() {
        val archive = bundledArchive()
        verifyEngineArchive(archive, sha256(archive), BuildConfig.BUNDLED_YT_DLP_VERSION)
    }

    @Test
    fun rejectsARealReleaseUnderAnotherVersion() {
        val archive = bundledArchive()
        val failure =
            assertThrows(EngineUpdateFailure::class.java) {
                verifyEngineArchive(archive, sha256(archive), "2099.1.1")
            }
        assertEquals(EngineProblem.Verification, failure.problem)
    }

    private fun bundledArchive(): File {
        val archive = File.createTempFile("engine-test-", ".tmp", context.cacheDir)
        archive.deleteOnExit()
        context.assets.open("engine/yt-dlp").use { input -> archive.outputStream().use { input.copyTo(it) } }
        return archive
    }

    private fun sha256(file: File): String = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).toHexString()
}
