package app.myownware.perseid

import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import app.myownware.perseid.core.download.DOWNLOAD_PATH
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.muxTracks
import app.myownware.perseid.core.download.publishMedia
import app.myownware.perseid.core.download.reserveExport
import app.myownware.perseid.core.download.withExtractor
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.TrackMerge
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID
import kotlin.io.path.createTempDirectory

class MediaExportTest {
    @Test
    fun mergesAndPublishesBothTracksWithOneExport() {
        runBlocking {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val resolver = context.contentResolver
            val folder = createTempDirectory(context.cacheDir.toPath()).toFile()
            val id = UUID.randomUUID().toString()
            val job = DownloadJob(id, "", MediaType.Video, "", "Perseid test $id", null, folder.path, TrackMerge.Mp4, 0)
            try {
                val tracks =
                    listOf("video.mp4", "audio.m4a").map { name ->
                        val assets = instrumentation.context.assets
                        val bytes = assets.open(name).use { it.readBytes() }
                        folder.resolve(name).apply { writeBytes(bytes) }
                    }
                val output = muxTracks(TrackMerge.Mp4, tracks, folder)
                withExtractor(output) { assertEquals(2, it.trackCount) }
                val saved = reserveExport(resolver, output, job)
                try {
                    assertEquals(saved, reserveExport(resolver, output, job))
                    publishMedia(resolver, output, job, saved)
                    publishMedia(resolver, output, job, saved)
                    assertArrayEquals(output.readBytes(), resolver.openInputStream(saved.uri)?.use { it.readBytes() })
                    val columns = arrayOf(MediaStore.MediaColumns.IS_PENDING, MediaStore.MediaColumns.RELATIVE_PATH)
                    checkNotNull(resolver.query(saved.uri, columns, null, null, null)).use { row ->
                        assertTrue(row.moveToFirst())
                        assertEquals(0, row.getInt(0))
                        assertEquals(DOWNLOAD_PATH, row.getString(1))
                    }
                } finally {
                    resolver.delete(saved.uri, null, null)
                }
            } finally {
                folder.deleteRecursively()
            }
        }
    }

    @Test
    fun publishesAPlaylistVideoInsideItsFolder() {
        runBlocking {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val resolver = context.contentResolver
            val folder = createTempDirectory(context.cacheDir.toPath()).toFile()
            val id = UUID.randomUUID().toString()
            val job =
                DownloadJob(id, "", MediaType.Audio, "", "Perseid test $id", null, folder.path, null, 0)
                    .copy(subfolder = "Perseid test playlist")
            try {
                val bytes =
                    instrumentation.context.assets
                        .open("audio.m4a")
                        .use { it.readBytes() }
                val media = folder.resolve("audio.m4a").apply { writeBytes(bytes) }
                val saved = reserveExport(resolver, media, job)
                try {
                    publishMedia(resolver, media, job, saved)
                    val columns = arrayOf(MediaStore.MediaColumns.RELATIVE_PATH)
                    checkNotNull(resolver.query(saved.uri, columns, null, null, null)).use { row ->
                        assertTrue(row.moveToFirst())
                        assertEquals("${DOWNLOAD_PATH}Perseid test playlist/", row.getString(0))
                    }
                } finally {
                    resolver.delete(saved.uri, null, null)
                }
            } finally {
                folder.deleteRecursively()
            }
        }
    }
}
