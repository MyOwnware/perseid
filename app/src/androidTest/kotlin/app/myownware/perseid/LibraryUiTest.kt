package app.myownware.perseid

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.download.publishMedia
import app.myownware.perseid.core.download.reserveExport
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.locale.AppLanguage
import app.myownware.perseid.core.locale.changeAppLanguage
import app.myownware.perseid.core.locale.localizedContext
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

class LibraryUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun englishLibrary() = checkLibrary(AppLanguage.English)

    @Test fun frenchLibrary() = checkLibrary(AppLanguage.French)

    @Test fun arabicLibrary() = checkLibrary(AppLanguage.Arabic)

    private fun checkLibrary(language: AppLanguage) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val container = (context.applicationContext as PerseidApp).container
        val title = "Library fixture ${UUID.randomUUID()}"
        val job = DownloadJob(title, "", MediaType.Video, "", title, null, "", null, 0, JobState.Saved)
        val source = File.createTempFile("library-test-", ".mp4", context.cacheDir)
        var fixture: DownloadJob? = null
        try {
            instrumentation.context.assets.open("video.mp4").use { input ->
                source.outputStream().use { input.copyTo(it) }
            }
            runBlocking {
                val export = reserveExport(context.contentResolver, source, job)
                fixture =
                    job.copy(contentUri = export.uri.toString(), mimeType = export.mime, sizeBytes = source.length())
                publishMedia(context.contentResolver, source, job, export)
                container.downloadDao.insert(checkNotNull(fixture))
            }
            changeAppLanguage(context, language)
            instrumentation.waitForIdleSync()
            ActivityScenario.launch(MainActivity::class.java).use { checkFilters(title) }
        } finally {
            runBlocking { fixture?.let { container.library.delete(it) } }
            source.delete()
            changeAppLanguage(context, AppLanguage.System)
        }
    }

    private fun checkFilters(title: String) {
        node(R.string.library_title).performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription(label(R.string.download_share)).assertExists()
        node(R.string.media_audio).performClick()
        node(R.string.library_no_results).assertExists()
        node(R.string.media_video).performClick()
        compose.onNodeWithText(title).assertExists()
        node(R.string.library_all).performClick()
        node(R.string.library_search).performTextInput("no matching video")
        node(R.string.library_no_results).assertExists()
    }

    private fun node(id: Int) = compose.onNodeWithText(label(id))

    private fun label(id: Int): String {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return localizedContext(context).getString(id)
    }
}
