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
import app.myownware.perseid.feature.settings.StorageDetailsScreen
import app.myownware.perseid.feature.settings.StorageViewModel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import java.nio.file.Files

class StorageDetailsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun detailsHideEmptyRowsAndClearDisappearsAfterRemovingPartials() {
        val context = compose.activity
        val database = Room.inMemoryDatabaseBuilder(context, DownloadDatabase::class.java).build()
        val transfers = context.noBackupFilesDir.resolve("transfers").apply { mkdirs() }
        val directory = Files.createTempDirectory(transfers.toPath(), "storage-test-").toFile()
        val partial = directory.resolve("part").apply { writeBytes(ByteArray(128)) }
        val storage = StorageViewModel(UnfinishedStorage(context, database, Mutex()))
        val id = directory.name
        try {
            runBlocking {
                val job = DownloadJob(id, "", MediaType.Video, "", id, null, directory.path, null, 0, JobState.Failed)
                database.downloads().insert(job)
            }
            compose.setContent { PerseidTheme { StorageDetailsScreen(storage) } }

            val clear = context.getString(R.string.settings_storage_clear)
            val unfinished = context.getString(R.string.settings_storage_unfinished, "").trim()
            compose.waitUntil(10_000) {
                val usage = storage.state.value.usage
                usage?.clearable == 128L
            }
            compose.onNodeWithText(unfinished, substring = true).assertExists()
            compose.onNodeWithText(clear).performClick()
            compose.onNodeWithText(context.getString(R.string.settings_storage_confirm)).assertExists()
            compose.onNode(hasText(clear) and hasAnyAncestor(isDialog())).performClick()
            compose.waitUntil(10_000) {
                val usage = storage.state.value.usage
                usage?.clearable == 0L
            }

            compose.onNodeWithText(clear).assertDoesNotExist()
            compose.onNodeWithText(unfinished, substring = true).assertDoesNotExist()
            assertFalse(partial.exists())
        } finally {
            database.close()
            directory.deleteRecursively()
        }
    }
}
