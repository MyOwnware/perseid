package app.myownware.perseid.feature.download

import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.PlaylistEntry
import app.myownware.perseid.core.preferences.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistNoticeTest {
    private val plenty = 100_000_000_000L

    @Test
    fun queuesUpToFiftyVideosWithoutAsking() {
        assertNull(playlistNotice(1, 1_000, plenty))
        assertNull(playlistNotice(50, 1_000, plenty))
    }

    @Test
    fun asksBeforeQueueingMoreThanFiftyVideos() {
        assertEquals(PlaylistNotice.Confirm(51), playlistNotice(51, 1_000, plenty))
        assertEquals(PlaylistNotice.Confirm(600), playlistNotice(600, null, plenty))
    }

    @Test
    fun refusesWhenTheEstimateDoesNotFitEvenBelowTheThreshold() {
        assertEquals(PlaylistNotice.NoSpace(5_000, 4_000), playlistNotice(3, 5_000, 4_000))
        assertEquals(PlaylistNotice.NoSpace(5_000, 4_000), playlistNotice(600, 5_000, 4_000))
        assertNull(playlistNotice(3, null, 0))
    }

    @Test
    fun estimatesFromDurationsAndTheChosenQuality() {
        val entries = listOf(entry(100), entry(200))
        assertEquals(300 * 16_000L, estimatedBytes(entries, MediaType.Audio, VideoQuality.UpTo1080))
        assertEquals(300 * 250_000L, estimatedBytes(entries, MediaType.Video, VideoQuality.UpTo720))
        assertEquals(300 * 500_000L, estimatedBytes(entries, MediaType.Video, VideoQuality.UpTo1080))
        assertEquals(300 * 1_000_000L, estimatedBytes(entries, MediaType.Video, VideoQuality.Best))
    }

    @Test
    fun countsEntriesWithoutDurationAtTheAverageAndGivesUpWithoutAny() {
        val entries = listOf(entry(100), entry(300), entry(null))
        assertEquals(600 * 16_000L, estimatedBytes(entries, MediaType.Audio, VideoQuality.Best))
        assertNull(estimatedBytes(listOf(entry(null)), MediaType.Audio, VideoQuality.Best))
    }

    private fun entry(seconds: Long?) = PlaylistEntry("https://example.org/$seconds", "Video", seconds)
}
