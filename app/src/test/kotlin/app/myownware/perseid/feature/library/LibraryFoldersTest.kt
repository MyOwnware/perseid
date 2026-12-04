package app.myownware.perseid.feature.library

import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.download.LibraryFolder
import app.myownware.perseid.core.engine.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryFoldersTest {
    private val music = LibraryFolder(1, "Music")
    private val podcasts = LibraryFolder(2, "Podcasts")
    private val folders = listOf(music, podcasts)

    private val song = saved("Sea Song", MediaType.Audio, music)
    private val episode = saved("Episode 12", MediaType.Audio, podcasts)
    private val clip = saved("Sea Clip", MediaType.Video, null)
    private val items = listOf(song, episode, clip)

    @Test
    fun rejectsBlankAndDuplicateNamesIgnoringCaseAndSpaces() {
        assertEquals(FolderNameProblem.Blank, folderNameProblem("   ", folders))
        assertEquals(FolderNameProblem.Taken, folderNameProblem(" music ", folders))
        assertNull(folderNameProblem("Lectures", folders))
    }

    @Test
    fun renamingMayKeepTheSameNameButNotTakeAnother() {
        assertNull(folderNameProblem("MUSIC", folders, editing = music))
        assertEquals(FolderNameProblem.Taken, folderNameProblem("Podcasts", folders, editing = music))
    }

    @Test
    fun libraryRootShowsOnlyItemsOutsideFolders() {
        assertEquals(listOf(clip), items.visibleIn(null, LibraryFilter.All, ""))
    }

    @Test
    fun openFolderShowsOnlyItsItems() {
        assertEquals(listOf(song), items.visibleIn(music, LibraryFilter.All, ""))
        assertEquals(emptyList<DownloadJob>(), items.visibleIn(music, LibraryFilter.Video, ""))
    }

    @Test
    fun searchFromTheRootLooksInsideEveryFolder() {
        assertEquals(listOf(song, clip), items.visibleIn(null, LibraryFilter.All, "sea"))
        assertEquals(listOf(song), items.visibleIn(music, LibraryFilter.All, "sea"))
    }

    private fun saved(
        title: String,
        type: MediaType,
        folder: LibraryFolder?,
    ) = DownloadJob(
        id = title,
        url = "",
        type = type,
        formatIds = "",
        title = title,
        thumbnailPath = null,
        stagingPath = "",
        merge = null,
        createdAt = 0,
        state = JobState.Saved,
        folderId = folder?.id,
    )
}
