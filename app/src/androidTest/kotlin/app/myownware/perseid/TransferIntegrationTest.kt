package app.myownware.perseid

import androidx.test.platform.app.InstrumentationRegistry
import app.myownware.perseid.core.download.DownloadError
import app.myownware.perseid.core.download.DownloadFailure
import app.myownware.perseid.core.download.HttpSource
import app.myownware.perseid.core.download.HttpTransfer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.concurrent.Executors
import kotlin.io.path.createTempDirectory

class TransferIntegrationTest {
    @Test
    fun pausedTransferResumesWithARefreshedUrl() =
        withFixture { server, target ->
            interrupt(server.source(), target)
            val partial = target.resolveSibling("media.mp4.part")
            assertTrue(partial.length() in 1 until server.bytes.size)
            HttpTransfer(server.source("/refreshed"), target).download {}
            assertArrayEquals(server.bytes, target.readBytes())
            assertFalse(partial.exists())
        }

    @Test
    fun ignoredRangePreservesThePartial() =
        withFixture { server, target ->
            interrupt(server.source(), target)
            val partial = target.resolveSibling("media.mp4.part")
            val before = partial.readBytes()
            server.refuseRange = true
            val transfer = HttpTransfer(server.source(), target)
            val failure = assertThrows(DownloadFailure::class.java) { transfer.download {} }
            assertEquals(DownloadError.CannotResume, failure.error)
            assertArrayEquals(before, partial.readBytes())
            assertFalse(target.exists())
        }

    @Test
    fun lowSpaceDoesNotPublishIncompleteBytes() =
        withFixture { server, target ->
            val transfer = HttpTransfer(server.source(), target) { throw DownloadFailure(DownloadError.NoSpace) }
            val failure = assertThrows(DownloadFailure::class.java) { transfer.download {} }
            assertEquals(DownloadError.NoSpace, failure.error)
            assertFalse(target.exists())
        }

    private fun interrupt(
        source: HttpSource,
        target: File,
    ) {
        assertThrows(IOException::class.java) {
            HttpTransfer(source, target).download {
                if (it.percent < 100) throw IOException("Test interruption")
            }
        }
    }

    private fun withFixture(block: (RangeServer, File) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = createTempDirectory(context.cacheDir.toPath()).toFile()
        try {
            RangeServer().use { block(it, File(directory, "media.mp4")) }
        } finally {
            directory.deleteRecursively()
        }
    }
}

private class RangeServer : AutoCloseable {
    val bytes = ByteArray(256 * 1024) { (it % 251).toByte() }

    @Volatile
    var refuseRange = false
    private val server = ServerSocket(0, 0, InetAddress.getByName("127.0.0.1"))
    private val executor = Executors.newSingleThreadExecutor()
    private val serving =
        executor.submit {
            while (!server.isClosed) server.accept().use(::respond)
        }

    fun source(path: String = "/media") =
        HttpSource(URI("http://127.0.0.1:${server.localPort}$path").toURL(), bytes.size.toLong(), "local-fixture")

    private fun respond(socket: Socket) {
        val reader = socket.getInputStream().bufferedReader()
        val request = generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
        val range = request.firstOrNull { it.startsWith("Range:", ignoreCase = true) }?.substringAfter("bytes=")
        val from = range?.substringBefore('-')?.toInt() ?: 0
        val last = range?.substringAfter('-')?.toInt()?.coerceAtMost(bytes.lastIndex) ?: bytes.lastIndex
        val partial = range != null && !refuseRange
        val first = if (partial) from else 0
        val end = if (partial) last else bytes.lastIndex
        val length = end - first + 1
        val status = if (partial) "206 Partial Content" else "200 OK"
        val header = if (partial) "Content-Range: bytes $first-$end/${bytes.size}\r\n" else ""
        val out = socket.getOutputStream()
        out.write("HTTP/1.1 $status\r\nContent-Length: $length\r\n$header".toByteArray())
        out.write("Connection: close\r\n\r\n".toByteArray())
        out.write(bytes, first, length)
    }

    override fun close() {
        server.close()
        serving.cancel(true)
        executor.shutdownNow()
    }
}
