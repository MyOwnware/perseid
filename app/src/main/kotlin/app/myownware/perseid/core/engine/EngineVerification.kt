package app.myownware.perseid.core.engine

import org.bouncycastle.openpgp.PGPException
import org.bouncycastle.openpgp.PGPObjectFactory
import org.bouncycastle.openpgp.PGPPublicKeyRingCollection
import org.bouncycastle.openpgp.PGPSignature
import org.bouncycastle.openpgp.PGPSignatureList
import org.bouncycastle.openpgp.PGPUtil
import org.bouncycastle.openpgp.operator.jcajce.JcaKeyFingerprintCalculator
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPContentVerifierBuilderProvider
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipInputStream

internal fun verifiedEngineChecksum(
    checksums: ByteArray,
    detached: ByteArray,
    publicKey: ByteArray,
): String {
    verifySignature(checksums, detached, publicKey)
    return checksums
        .decodeToString()
        .lineSequence()
        .mapNotNull { ENGINE_CHECKSUM.matchEntire(it)?.groupValues?.get(1) }
        .singleOrNull()
        ?.lowercase()
        ?: throw EngineUpdateFailure(EngineProblem.Checksum)
}

internal fun verifyEngineArchive(
    archive: File,
    expected: String,
    version: String,
) {
    if (sha256(archive) != expected) throw EngineUpdateFailure(EngineProblem.Checksum)
    verifyArchiveVersion(archive, version)
}

private fun sha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var count = input.read(buffer)
        while (count != -1) {
            digest.update(buffer, 0, count)
            count = input.read(buffer)
        }
    }
    return digest.digest().toHexString()
}

private fun verifyArchiveVersion(
    archive: File,
    version: String,
) {
    val found =
        try {
            archiveVersion(archive)
        } catch (failure: IOException) {
            throw EngineUpdateFailure(EngineProblem.Version, failure)
        }
    if (found != version) throw EngineUpdateFailure(EngineProblem.Version, IOException("Archive version is $found"))
}

// Android's ZipFile rejects archives that do not start with a zip header, and yt-dlp starts with a shebang line.
private fun archiveVersion(archive: File): String? =
    BufferedInputStream(archive.inputStream()).use { input ->
        skipShebang(input)
        val zip = ZipInputStream(input)
        generateSequence { zip.nextEntry }.firstOrNull { it.name == "yt_dlp/version.py" } ?: return null
        zip
            .bufferedReader()
            .lineSequence()
            .take(VERSION_HEADER_LINES)
            .firstNotNullOfOrNull { VERSION_LINE.matchEntire(it)?.groupValues?.get(1) }
    }

private fun skipShebang(input: BufferedInputStream) {
    input.mark(MAX_SHEBANG_BYTES)
    if (input.read() == '#'.code && input.read() == '!'.code) {
        repeat(MAX_SHEBANG_BYTES - 2) { if (input.read() == '\n'.code) return }
    }
    input.reset()
}

private fun verifySignature(
    data: ByteArray,
    detached: ByteArray,
    publicKey: ByteArray,
) {
    val valid =
        try {
            val calculator = JcaKeyFingerprintCalculator()
            val keys = PGPPublicKeyRingCollection(PGPUtil.getDecoderStream(publicKey.inputStream()), calculator)
            val packets = PGPObjectFactory(PGPUtil.getDecoderStream(detached.inputStream()), calculator)
            val signatures = packets.nextObject() as? PGPSignatureList
            val signature = signatures?.takeIf { it.size() == 1 }?.get(0)
            signature != null && packets.nextObject() == null && verifyPinned(data, signature, keys)
        } catch (failure: IOException) {
            signatureFailure(failure)
        } catch (failure: PGPException) {
            signatureFailure(failure)
        } catch (failure: IllegalArgumentException) {
            signatureFailure(failure)
        }
    if (!valid) signatureFailure(null)
}

private fun signatureFailure(cause: Throwable?): Nothing = throw EngineUpdateFailure(EngineProblem.Signature, cause)

private fun verifyPinned(
    data: ByteArray,
    signature: PGPSignature,
    keys: PGPPublicKeyRingCollection,
): Boolean {
    val key = keys.getPublicKey(signature.keyID)
    if (key == null || key.fingerprint.toHexString() != SIGNING_FINGERPRINT ||
        signature.signatureType != PGPSignature.BINARY_DOCUMENT
    ) {
        return false
    }
    signature.init(JcaPGPContentVerifierBuilderProvider(), key)
    signature.update(data)
    return signature.verify()
}

private val ENGINE_CHECKSUM = Regex("([0-9a-fA-F]{64}) [ *]yt-dlp")
private val VERSION_LINE = Regex("__version__ = '([0-9.]+)'")
private const val SIGNING_FINGERPRINT = "ac0cbbe6848d6a873464af4e57cf65933b5a7581"

private const val VERSION_HEADER_LINES = 10
private const val MAX_SHEBANG_BYTES = 128
