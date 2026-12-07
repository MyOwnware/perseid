package app.myownware.perseid.core.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistMetadataTest {
    @Test
    fun aFlatPlaylistIsRecognised() {
        val json = """{"_type": "playlist", "id": "die-bergretter-104", "entries": [{"_type": "url", "url": "x"}]}"""
        assertTrue(readMetadata(json).isPlaylist())
    }

    @Test
    fun aSingleVideoIsNotAPlaylist() {
        assertFalse(readMetadata("""{"_type": "video", "id": "x5kesuj", "formats": []}""").isPlaylist())
        assertFalse(readMetadata("""{"id": "x5kesuj", "url": "https://example.org/a.mp4"}""").isPlaylist())
    }
}
