package app.myownware.perseid.feature.download

import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.PlaylistEntry
import app.myownware.perseid.core.engine.PlaylistHeader
import app.myownware.perseid.core.engine.PlaylistLine
import app.myownware.perseid.core.engine.Unavailable
import app.myownware.perseid.core.engine.parsePlaylistLine
import app.myownware.perseid.core.preferences.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistPreviewTest {
    private val empty = PlaylistPreview("https://example.org/list", MediaType.Video, VideoQuality.UpTo1080)

    @Test
    fun checksAvailableEntriesAsTheyArriveButNotSavedOrUnavailableOnes() {
        val preview = empty.with(entry("a"), entry("b", Unavailable.Private), entry("c"), saved = setOf("c"))

        assertEquals(listOf("a"), preview.selectedEntries.map { it.url })
        assertEquals(setOf("c"), preview.saved)
        assertTrue(preview.allSelected)
    }

    @Test
    fun unavailableEntriesIgnoreToggles() {
        val preview = empty.with(entry("a", Unavailable.MembersOnly))
        assertEquals(emptySet<String>(), preview.toggle("a").selected)
    }

    @Test
    fun aSavedEntryCanStillBeCheckedByHand() {
        val preview = empty.with(entry("a"), saved = setOf("a")).toggle("a")
        assertEquals(setOf("a"), preview.selected)
        assertEquals(setOf<String>(), preview.toggle("a").selected)
    }

    @Test
    fun selectNoneAlsoLeavesLaterArrivalsUncheckedUntilSelectAll() {
        val none = empty.with(entry("a")).selectNone().with(entry("b"))
        assertEquals(emptySet<String>(), none.selected)
        assertFalse(none.allSelected)

        val all = none.selectAll().with(entry("c"))
        assertEquals(setOf("a", "b", "c"), all.selected)
    }

    @Test
    fun selectAllSkipsSavedAndUnavailableEntries() {
        val preview =
            empty
                .with(entry("a"), entry("b", Unavailable.Deleted), entry("c"), saved = setOf("c"))
                .selectNone()
                .selectAll()
        assertEquals(setOf("a"), preview.selected)
    }

    @Test
    fun keepsTheFirstHeaderAndIgnoresRepeatedEntries() {
        val first = PlaylistLine(PlaylistHeader("Webb", "NASA", 15), entry("a"))
        val again = PlaylistLine(PlaylistHeader("Other", null, null), entry("a"))
        val preview = empty.withLine(first) { false }.withLine(again) { false }

        assertEquals(PlaylistHeader("Webb", "NASA", 15), preview.header)
        assertEquals(1, preview.entries.size)
    }

    @Test
    fun totalDurationIsShownOnlyWhenEveryEntryHasOne() {
        assertEquals(30L, empty.with(entry("a", seconds = 10), entry("b", seconds = 20)).totalSeconds)
        assertNull(empty.with(entry("a", seconds = 10), entry("b")).totalSeconds)
        assertNull(empty.totalSeconds)
    }

    @Test
    fun handlesALongChannelTab() {
        val lines =
            requireNotNull(javaClass.getResource("/playlists/nasa-videos.jsonl"))
                .readText()
                .lines()
                .mapNotNull(::parsePlaylistLine)
        val saved = lines.take(5).map { it.entry.url }.toSet()

        var preview = empty
        lines.forEach { line -> preview = preview.withLine(line) { it in saved } }

        assertEquals(600, preview.entries.size)
        assertEquals(595, preview.selected.size)
        assertTrue(preview.allSelected)
        assertEquals(0, preview.selectNone().selectedEntries.size)
        assertEquals(lines.drop(5).map { it.entry.url }, preview.selectedEntries.map { it.url })
    }

    @Test
    fun asksForConfirmationAboveFiftyVideos() {
        assertFalse(needsConfirmation(1))
        assertFalse(needsConfirmation(50))
        assertTrue(needsConfirmation(51))
        assertTrue(needsConfirmation(600))
    }

    private fun entry(
        url: String,
        unavailable: Unavailable? = null,
        seconds: Long? = null,
    ) = PlaylistEntry(url, url.uppercase(), seconds, unavailable = unavailable)

    private fun PlaylistPreview.with(
        vararg entries: PlaylistEntry,
        saved: Set<String> = emptySet(),
    ): PlaylistPreview =
        entries.fold(this) { preview, entry ->
            preview.withLine(PlaylistLine(PlaylistHeader(null, null, null), entry)) { it in saved }
        }
}
