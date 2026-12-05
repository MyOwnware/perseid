package app.myownware.perseid

import androidx.test.platform.app.InstrumentationRegistry
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.download.LibraryFolder
import app.myownware.perseid.core.engine.MediaType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.UUID

class LibraryOrderDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container = (context.applicationContext as PerseidApp).container

    @Test
    fun customOrderIsKeptAndNewOrMovedFilesGoOnTop() =
        runBlocking {
            val folder = container.folders.create("Order ${UUID.randomUUID()}")
            val other = container.folders.create("Other ${UUID.randomUUID()}")
            val jobs = (1..4).map { saved(it.toLong(), folder) }
            try {
                jobs.take(3).forEach { container.downloadDao.insert(it) }
                assertEquals(listOf("3", "2", "1"), titlesIn(folder))

                container.folders.reorder(jobs.take(3).map(DownloadJob::id))
                assertEquals(listOf("1", "2", "3"), titlesIn(folder))

                container.downloadDao.insert(jobs[3])
                assertEquals(listOf("4", "1", "2", "3"), titlesIn(folder))

                container.folders.reorder(listOf(jobs[0], jobs[3], jobs[1], jobs[2]).map(DownloadJob::id))
                container.folders.move(jobs[2], other)
                container.folders.move(jobs[2], folder)
                assertEquals(listOf("3", "1", "4", "2"), titlesIn(folder))
            } finally {
                jobs.forEach { container.library.delete(it) }
                listOf(folder, other).forEach { container.folders.delete(LibraryFolder(it, "")) }
            }
        }

    private suspend fun titlesIn(folder: Long) =
        container.library.items
            .first()
            .filter { it.folderId == folder }
            .map(DownloadJob::title)

    private fun saved(
        finishedAt: Long,
        folder: Long,
    ) = DownloadJob(
        id = UUID.randomUUID().toString(),
        url = "",
        type = MediaType.Audio,
        formatIds = "",
        title = finishedAt.toString(),
        thumbnailPath = null,
        stagingPath = "",
        merge = null,
        createdAt = 0,
        state = JobState.Saved,
        finishedAt = finishedAt,
        folderId = folder,
    )
}
