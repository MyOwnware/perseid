package app.myownware.perseid.feature.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaLinkTest {
    @Test
    fun extractsFirstLinkFromSharedText() {
        val input = "Watch this! (https://example.org/watch?v=12). Another link: https://other.example/video"
        assertEquals("https://example.org/watch?v=12", firstSharedLink(input))
    }

    @Test
    fun skipsInvalidCandidatesAndStopsAtUnicodeWhitespace() {
        assertEquals("https://example.org/video", firstSharedLink("https:///broken https://example.org/video watch"))
    }

    @Test
    fun validatesOnlyHttpLinksWithHostsAndWithoutCredentials() {
        assertEquals("https://example.org/video", validatedLink(" https://example.org/video "))
        val invalid =
            listOf(
                "example.org",
                "ftp://example.org/video",
                "https:///video",
                "https://user@example.org/video",
            )
        for (text in invalid) {
            assertNull(validatedLink(text))
        }
    }

    @Test
    fun detectsPlaylistsButNotSingleVideosInsideThem() {
        val playlists =
            listOf(
                "https://www.youtube.com/playlist?list=PL123",
                "https://m.youtube.com/@creator/videos",
                "https://www.youtube.com/channel/UC123",
                "https://soundcloud.com/artist/sets/album",
                "https://vimeo.com/showcase/123",
                "https://artist.bandcamp.com/album/record",
                "https://music.youtube.com/playlist?list=RDCLAK5uy_kb7EBi6y3GrtJri4_ZH56Ms786DFEimbM",
            )
        val singles =
            listOf(
                "https://www.youtube.com/watch?v=abc&list=PL123",
                "https://youtu.be/abc?list=PL123",
                "https://www.youtube.com/@creator/shorts/abc",
                "https://www.youtube.com/shorts/abc",
                "https://www.tiktok.com/@user/video/123",
                "https://soundcloud.com/artist/track",
                "https://vimeo.com/123",
                "https://www.youtube.com/playlist?list=RD1C_zuHf6lP4",
                "https://www.youtube.com/playlist?list=",
            )
        playlists.forEach { assertTrue(it, isPlaylistLink(it)) }
        singles.forEach { assertFalse(it, isPlaylistLink(it)) }
    }

    @Test
    fun opensAMixAsTheVideoItStartedFrom() {
        assertEquals(
            "https://www.youtube.com/watch?v=1C_zuHf6lP4",
            singleVideoForMix("https://www.youtube.com/playlist?list=RD1C_zuHf6lP4"),
        )
        assertEquals(
            "https://www.youtube.com/watch?v=1C_zuHf6lP4",
            singleVideoForMix("https://m.youtube.com/playlist?list=RDAMVM1C_zuHf6lP4&si=x"),
        )
        val unchanged =
            listOf(
                "https://www.youtube.com/watch?v=1C_zuHf6lP4&list=RD1C_zuHf6lP4",
                "https://www.youtube.com/playlist?list=PL2aBZuCeDwlQTMjNAeDU5wVqqm4KPECIT",
                "https://music.youtube.com/playlist?list=RDCLAK5uy_kb7EBi6y3GrtJri4_ZH56Ms786DFEimbM",
                "https://www.youtube.com/playlist?list=RDMM",
                "https://example.org/playlist?list=RD1C_zuHf6lP4",
            )
        unchanged.forEach { assertEquals(it, it, singleVideoForMix(it)) }
    }

    @Test
    fun listsTheVideosTabOfAChannelHome() {
        assertEquals("https://www.youtube.com/@NASA/videos", playlistListingLink("https://www.youtube.com/@NASA"))
        assertEquals("https://www.youtube.com/@NASA/videos", playlistListingLink("https://www.youtube.com/@NASA/"))
        assertEquals(
            "https://m.youtube.com/channel/UCLA_DiR1FfKNvjuUpBHmylQ/videos?si=x",
            playlistListingLink("https://m.youtube.com/channel/UCLA_DiR1FfKNvjuUpBHmylQ?si=x"),
        )
        val unchanged =
            listOf(
                "https://www.youtube.com/@NASA/shorts",
                "https://www.youtube.com/@NASA/videos",
                "https://www.youtube.com/playlist?list=PL123",
                "https://soundcloud.com/artist/sets/album",
                "https://www.zdf.de/serien/die-bergretter-104?staffel=2",
            )
        unchanged.forEach { assertEquals(it, it, playlistListingLink(it)) }
    }

    @Test
    fun matchesTheSameYoutubeVideoWhateverTheLinkForm() {
        val forms =
            listOf(
                "https://www.youtube.com/watch?v=1C_zuHf6lP4",
                "https://m.youtube.com/watch?v=1C_zuHf6lP4&list=PL123&index=2",
                "https://youtu.be/1C_zuHf6lP4?si=abc",
                "https://www.youtube.com/shorts/1C_zuHf6lP4",
                "https://music.youtube.com/watch?feature=share&v=1C_zuHf6lP4",
                "https://www.youtube.com/live/1C_zuHf6lP4",
            )
        forms.forEach { assertEquals(it, "youtube:1C_zuHf6lP4", mediaKey(it)) }
        assertNotEquals(mediaKey(forms.first()), mediaKey("https://www.youtube.com/watch?v=nmMRMIE3MGw"))
    }

    @Test
    fun matchesOtherSitesByTheirLinkWithoutPrefixOrTrailingSlash() {
        val episode = "https://www.zdf.de/video/serien/die-bergretter-104/falsches-spiel-126"
        assertEquals(mediaKey(episode), mediaKey("https://zdf.de/video/serien/die-bergretter-104/falsches-spiel-126/"))
        assertEquals(mediaKey(episode), mediaKey("$episode#top"))
        val other = "https://www.zdf.de/video/serien/die-bergretter-104/hoffnungsschimmer-124"
        assertNotEquals(mediaKey(episode), mediaKey(other))
        assertNotEquals(mediaKey("https://example.org/watch?id=1"), mediaKey("https://example.org/watch?id=2"))
    }

    @Test
    fun namesTheSiteWithoutWwwOrMobilePrefix() {
        assertEquals("youtube.com", siteName("https://www.youtube.com/watch?v=abc"))
        assertEquals("facebook.com", siteName("https://m.facebook.com/watch/?v=1"))
        assertEquals("vm.tiktok.com", siteName("https://vm.tiktok.com/ZM123/"))
    }
}
