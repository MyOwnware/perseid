package app.myownware.perseid

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import app.myownware.perseid.core.design.PerseidTheme
import app.myownware.perseid.core.download.DownloadDatabase
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.download.UnfinishedStorage
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.feature.library.LibraryFiles
import app.myownware.perseid.feature.settings.StorageSection
import app.myownware.perseid.feature.settings.StorageViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.nio.file.Files

class StorageSectionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun clearDeletesSavedFilesAndPartialsAfterConfirming() {
        val context = compose.activity
        val database = Room.inMemoryDatabaseBuilder(context, DownloadDatabase::class.java).build()
        val transfers = context.noBackupFilesDir.resolve("transfers").apply { mkdirs() }
        val directory = Files.createTempDirectory(transfers.toPath(), "storage-test-").toFile()
        val partial = directory.resolve("part").apply { writeBytes(ByteArray(PARTIAL_BYTES)) }
        val library = LibraryFiles(database.library(), context.contentResolver)
        val storage = StorageViewModel(UnfinishedStorage(context, database, Mutex()), library::deleteAll)
        try {
            runBlocking {
                database.downloads().insert(job(directory.name, directory.path, JobState.Failed, null))
                database.downloads().insert(job("saved", "", JobState.Saved, SAVED_BYTES))
            }
            compose.setContent { PerseidTheme { StorageSection(storage) } }

            val clear = context.getString(R.string.settings_storage_clear)
            compose.waitUntil(10_000) { storage.state.value.bytes == SAVED_BYTES + PARTIAL_BYTES }
            compose.onNodeWithText(clear).performClick()
            compose.onNodeWithText(context.getString(R.string.settings_storage_confirm)).assertExists()
            val delete = context.getString(R.string.library_delete)
            compose.onNode(hasText(delete) and hasAnyAncestor(isDialog())).performClick()
            compose.waitUntil(10_000) { storage.state.value.bytes == 0L }

            compose.onNodeWithText(clear).assertDoesNotExist()
            assertFalse(partial.exists())
            assertTrue(runBlocking { library.items.first().isEmpty() })
        } finally {
            database.close()
            directory.deleteRecursively()
        }
    }

    private fun job(
        id: String,
        staging: String,
        state: JobState,
        size: Long?,
    ) = DownloadJob(
        id = id,
        url = "",
        type = MediaType.Video,
        formatIds = "",
        title = id,
        thumbnailPath = null,
        stagingPath = staging,
        merge = null,
        createdAt = 0,
        state = state,
        sizeBytes = size,
    )

    private companion object {
        const val PARTIAL_BYTES = 128
        const val SAVED_BYTES = 1_000L
    }
}
