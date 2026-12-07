package app.myownware.perseid.feature.download

import app.myownware.perseid.core.download.DownloadError
import app.myownware.perseid.core.download.DownloadFailure
import app.myownware.perseid.core.engine.MediaOption
import app.myownware.perseid.core.engine.MediaOptions
import app.myownware.perseid.core.engine.MediaPreview
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.preferences.Preferences
import app.myownware.perseid.core.preferences.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DownloadDefaultsTest {
    private val qualities = listOf(2160, 1440, 1080, 600, 500).map { option(it) }

    @Test
    fun usesTheHighestQualityAtOrBelowTheLimitOrTheLowestAboveIt() {
        assertEquals(2, defaultVideoIndex(qualities))
        assertEquals(3, defaultVideoIndex(qualities, VideoQuality.UpTo720))
        assertEquals(4, defaultVideoIndex(qualities, VideoQuality.UpTo480))
        assertEquals(0, defaultVideoIndex(qualities, VideoQuality.Best))
        assertEquals(0, defaultVideoIndex(listOf(option(null))))
        assertEquals(-1, defaultVideoIndex(emptyList()))
    }

    @Test
    fun preselectsTheDefaultTypeWhenAvailableAndFallsBackToTheOtherType() {
        val audio = option(null)
        val both = MediaPreview("Video", options = MediaOptions(qualities, audio))
        val defaults = Preferences(choice = MediaType.Audio, quality = VideoQuality.UpTo720)
        assertEquals(MediaType.Audio, initialPreview(both, "", defaults).type)
        assertEquals(3, initialPreview(both, "", defaults).videoIndex)
        assertEquals(MediaType.Video, initialPreview(both.copy(options = MediaOptions(qualities)), "", defaults).type)
        val audioOnly = both.copy(options = MediaOptions(audio = audio))
        assertEquals(MediaType.Audio, initialPreview(audioOnly, "", Preferences()).type)
    }

    @Test
    fun aSharedDownloadUsesTheClosestLowerQualityWhenTheDefaultIsMissing() {
        val media = MediaPreview("Clip", options = MediaOptions(listOf(1440, 900, 360).map(::named)))
        val request = defaultRequest(media, "https://example.org/v", Preferences(quality = VideoQuality.UpTo1080))
        assertEquals(listOf("900p"), request.formatIds)
        assertEquals(MediaType.Video, request.type)
        assertEquals("Clip", request.title)
    }

    @Test
    fun aSharedDownloadWithNothingToSaveIsRefused() {
        val failure =
            assertThrows(DownloadFailure::class.java) {
                defaultRequest(MediaPreview("Empty"), "https://example.org/v", Preferences())
            }
        assertEquals(DownloadError.Refused, failure.error)
    }

    private fun named(height: Int) = MediaOption(listOf("${height}p"), height, null)

    private fun option(height: Int?) = MediaOption(listOf("format"), height, null)
}
