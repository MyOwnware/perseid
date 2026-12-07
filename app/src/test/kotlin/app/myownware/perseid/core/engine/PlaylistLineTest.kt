package app.myownware.perseid.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistLineTest {
    @Test
    fun readsEveryEntryOfALongChannelTab() {
        val lines = fixture().map { requireNotNull(parsePlaylistLine(it)) }

        assertEquals(600, lines.size)
        assertEquals(PlaylistHeader("NASA - Videos", "NASA", null), lines.first().header)
        val first = lines.first().entry
        assertEquals("https://www.youtube.com/watch?v=Lbnb_HZP9io", first.url)
        assertEquals("The Europa Concept (Full Documentary)", first.title)
        assertEquals(3767L, first.durationSeconds)
        assertEquals(true, first.thumbnailUrl?.contains("/vi/Lbnb_HZP9io/"))
        assertEquals(600, lines.map { it.entry.url }.toSet().size)
        assertEquals(0, lines.count { it.entry.unavailable != null })
    }

    @Test
    fun picksTheSmallestThumbnailWideEnoughForARow() {
        val line =
            entry(
                """"thumbnails": [{"url": "https://i.example/a.jpg", "width": 168},
                {"url": "https://i.example/b.jpg", "width": 246}, {"url": "https://i.example/c.jpg", "width": 336}]""",
            )
        assertEquals("https://i.example/b.jpg", line?.entry?.thumbnailUrl)
    }

    @Test
    fun marksEntriesThatCannotBeDownloaded() {
        assertEquals(Unavailable.Private, entry(""""title": "[Private video]"""")?.entry?.unavailable)
        assertEquals(Unavailable.Private, entry(""""availability": "private"""")?.entry?.unavailable)
        assertEquals(Unavailable.Deleted, entry(""""title": "[Deleted video]"""")?.entry?.unavailable)
        assertEquals(Unavailable.MembersOnly, entry(""""availability": "subscriber_only"""")?.entry?.unavailable)
        assertEquals(Unavailable.MembersOnly, entry(""""availability": "premium_only"""")?.entry?.unavailable)
        assertEquals(Unavailable.NotYet, entry(""""live_status": "is_upcoming"""")?.entry?.unavailable)
        assertNull(entry(""""live_status": "was_live"""")?.entry?.unavailable)
    }

    @Test
    fun keepsEpisodesWithoutDurationOrThumbnail() {
        val line =
            parsePlaylistLine(
                """{"_type": "url", "ie_key": "ZDF", "id": "falsches-spiel-126", "title": "Falsches Spiel",
                "url": "https://www.zdf.de/video/serien/die-bergretter-104/falsches-spiel-126",
                "playlist": "Die Bergretter - Season 2", "playlist_title": "Die Bergretter - Season 2",
                "playlist_uploader": null, "playlist_count": null}""".lines().joinToString(" ") {
                    it.trim()
                },
            )
        val expected =
            PlaylistEntry("https://www.zdf.de/video/serien/die-bergretter-104/falsches-spiel-126", "Falsches Spiel")
        assertEquals(expected, line?.entry)
        assertEquals(PlaylistHeader("Die Bergretter - Season 2", null, null), line?.header)
    }

    @Test
    fun skipsLogLinesNestedPlaylistsAndBrokenJson() {
        assertNull(parsePlaylistLine("[youtube:tab] Downloading page 2"))
        val tab = """{"_type": "url", "ie_key": "YoutubeTab", "url": "https://www.youtube.com/@NASA/shorts"}"""
        assertNull(parsePlaylistLine(tab))
        assertNull(parsePlaylistLine("""{"_type": "playlist", "id": "x", "entries": []}"""))
        assertNull(parsePlaylistLine("""{"_type": "url", "url": """))
        assertNull(parsePlaylistLine("""{"_type": "url", "title": "No link"}"""))
    }

    private fun entry(fields: String): PlaylistLine? {
        val json = """{"_type": "url", "url": "https://www.youtube.com/watch?v=x", $fields}"""
        return parsePlaylistLine(json.replace('\n', ' '))
    }

    private fun fixture(): List<String> =
        requireNotNull(javaClass.getResource("/playlists/nasa-videos.jsonl"))
            .readText()
            .lines()
            .filter { it.isNotBlank() }
}
