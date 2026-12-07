package app.myownware.perseid.feature.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
            )
        playlists.forEach { assertTrue(it, isPlaylistLink(it)) }
        singles.forEach { assertFalse(it, isPlaylistLink(it)) }
    }

    @Test
    fun namesTheSiteWithoutWwwOrMobilePrefix() {
        assertEquals("youtube.com", siteName("https://www.youtube.com/watch?v=abc"))
        assertEquals("facebook.com", siteName("https://m.facebook.com/watch/?v=1"))
        assertEquals("vm.tiktok.com", siteName("https://vm.tiktok.com/ZM123/"))
    }
}
