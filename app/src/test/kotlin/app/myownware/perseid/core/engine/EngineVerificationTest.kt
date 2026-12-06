package app.myownware.perseid.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class EngineVerificationTest {
    private val artifacts = File("src/main/assets/engine")
    private val key = File(artifacts, "yt-dlp-public.key").readBytes()
    private val checksums = fixture("SHA2-256SUMS")
    private val signature = fixture("SHA2-256SUMS.sig")

    @Test
    fun authenticReleaseMatchesTheArchive() {
        val expected = verifiedEngineChecksum(checksums, signature, key)
        verifyEngineArchive(File(artifacts, "yt-dlp"), expected, "2026.11.23")
    }

    @Test
    fun currentUpstreamReleaseVerifies() {
        val expected =
            verifiedEngineChecksum(fixture("2026.12.06/SHA2-256SUMS"), fixture("2026.12.06/SHA2-256SUMS.sig"), key)
        verifyEngineArchive(fixtureFile("2026.12.06/yt-dlp"), expected, "2026.12.06")
    }

    @Test
    fun modifiedChecksumListAndWrongSignatureFailTheSignatureCheck() {
        assertFailure(EngineProblem.Signature) {
            verifiedEngineChecksum(checksums.copyOf(checksums.size - 1), signature, key)
        }
        assertFailure(EngineProblem.Signature) {
            verifiedEngineChecksum(checksums, signature.copyOf(signature.size - 64), key)
        }
        assertFailure(EngineProblem.Signature) {
            verifiedEngineChecksum(fixture("2026.12.06/SHA2-256SUMS"), signature, key)
        }
    }

    @Test
    fun wrongChecksumFailsTheChecksumCheck() {
        val expected = verifiedEngineChecksum(checksums, signature, key)
        assertFailure(EngineProblem.Checksum) {
            verifyEngineArchive(File(artifacts, "yt-dlp"), "0".repeat(expected.length), "2026.11.23")
        }
    }

    @Test
    fun replayUnderAnotherVersionFailsTheVersionCheck() {
        val expected = verifiedEngineChecksum(checksums, signature, key)
        assertFailure(EngineProblem.Version) { verifyEngineArchive(File(artifacts, "yt-dlp"), expected, "2026.12.06") }
    }

    private fun fixture(name: String): ByteArray {
        val resource = requireNotNull(javaClass.getResourceAsStream("/engine/$name"))
        return resource.use { it.readBytes() }
    }

    private fun fixtureFile(name: String): File = File(requireNotNull(javaClass.getResource("/engine/$name")).toURI())

    private fun assertFailure(
        problem: EngineProblem,
        action: () -> Unit,
    ) {
        val failure = assertThrows(EngineUpdateFailure::class.java) { action() }
        assertEquals(problem, failure.problem)
    }
}
