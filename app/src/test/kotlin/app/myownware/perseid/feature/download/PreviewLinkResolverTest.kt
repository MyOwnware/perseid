package app.myownware.perseid.feature.download

import android.graphics.Bitmap
import app.myownware.perseid.core.download.DownloadError
import app.myownware.perseid.core.download.DownloadFailure
import app.myownware.perseid.core.engine.MediaOption
import app.myownware.perseid.core.engine.MediaOptions
import app.myownware.perseid.core.engine.MediaPreview
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.PreviewEngine
import app.myownware.perseid.core.engine.PreviewError
import app.myownware.perseid.core.engine.PreviewFailure
import app.myownware.perseid.core.preferences.VideoQuality
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PreviewLinkResolverTest {
    @Test
    fun readsTheLinkAndUsesTheDefaults() =
        runBlocking {
            val video = MediaOption(listOf("720p"), 720, null)
            val options = MediaOptions(listOf(video), MediaOption(listOf("a"), null, null))
            val resolver = PreviewLinkResolver(FakeEngine { MediaPreview("Clip", options = options) })
            val resolved = resolver.resolve(URL, MediaType.Audio, VideoQuality.UpTo1080)
            assertEquals(MediaType.Audio, resolved.request.type)
            assertEquals(listOf("a"), resolved.request.formatIds)
        }

    @Test
    fun previewErrorsBecomeDownloadErrors() {
        val expected =
            mapOf(
                PreviewError.Offline to DownloadError.Offline,
                PreviewError.SignIn to DownloadError.SignIn,
                PreviewError.InstagramSignIn to DownloadError.SignIn,
                PreviewError.NotFound to DownloadError.NotFound,
                PreviewError.Unsupported to DownloadError.Unsupported,
                PreviewError.SiteChanged to DownloadError.SiteChanged,
                PreviewError.Playlist to DownloadError.Playlist,
                PreviewError.Unknown to DownloadError.Unknown,
            )
        for ((preview, download) in expected) {
            val resolver = PreviewLinkResolver(FakeEngine { throw PreviewFailure(preview) })
            val failure =
                assertThrows(DownloadFailure::class.java) {
                    runBlocking { resolver.resolve(URL, MediaType.Video, VideoQuality.UpTo1080) }
                }
            assertEquals(download, failure.error)
        }
    }

    private class FakeEngine(
        private val result: () -> MediaPreview,
    ) : PreviewEngine {
        override suspend fun prepare() = Unit

        override suspend fun preview(url: String) = result()

        override suspend fun thumbnail(url: String): Bitmap? = null
    }
}

private const val URL = "https://example.org/video"
