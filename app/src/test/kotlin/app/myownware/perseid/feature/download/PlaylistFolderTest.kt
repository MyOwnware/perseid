package app.myownware.perseid.feature.download

import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.relativePath
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.feature.library.FOLDER_NAME_MAX_LENGTH
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistFolderTest {
    @Test
    fun keepsReadableTitlesAsTheyAre() {
        assertEquals("James Webb Space Telescope", playlistFolderName("James Webb Space Telescope"))
        assertEquals("Die Bergretter - Season 2", playlistFolderName("Die Bergretter - Season 2"))
        assertEquals("قائمة التشغيل", playlistFolderName("قائمة التشغيل"))
    }

    @Test
    fun replacesCharactersThatCannotBeInAFolderName() {
        assertEquals("AC DC Live at Wembley", playlistFolderName("AC/DC: Live at \"Wembley\""))
        assertEquals("What Why", playlistFolderName("What?\tWhy*"))
        assertEquals("Hidden", playlistFolderName("..Hidden.."))
    }

    @Test
    fun shortensLongTitlesWithoutSplittingACharacter() {
        val name = playlistFolderName("🚀".repeat(60))
        assertEquals(FOLDER_NAME_MAX_LENGTH, name.codePointCount(0, name.length))
        assertEquals("a".repeat(39), playlistFolderName("a".repeat(39) + " tail"))
    }

    @Test
    fun fallsBackWhenNothingIsLeft() {
        assertEquals("Playlist", playlistFolderName(null))
        assertEquals("Playlist", playlistFolderName(" ?*/ . "))
    }

    @Test
    fun savesPlaylistVideosInTheirOwnFolder() {
        val single = DownloadJob("id", "url", MediaType.Video, "", "Title", null, "staging", null, 0)
        assertEquals("Download/Perseid/", single.relativePath)
        assertEquals("Download/Perseid/Webb/", single.copy(subfolder = "Webb").relativePath)
    }
}
