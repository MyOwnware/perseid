package app.myownware.perseid

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.myownware.perseid.core.design.PerseidTheme
import app.myownware.perseid.core.download.DownloadError
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.engine.MediaOption
import app.myownware.perseid.core.engine.MediaOptions
import app.myownware.perseid.core.engine.MediaPreview
import app.myownware.perseid.core.engine.MediaSize
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.PreviewEngine
import app.myownware.perseid.feature.download.DownloadControls
import app.myownware.perseid.feature.download.DownloadScreen
import app.myownware.perseid.feature.download.DownloadStatus
import app.myownware.perseid.feature.download.DownloadViewModel
import app.myownware.perseid.feature.download.RecentlySaved
import app.myownware.perseid.feature.library.LibraryViewModel
import org.junit.Rule
import org.junit.Test

class DownloadUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun emptyThenLoadedPreviewShowsTheSelectedDownloadType() {
        val model = DownloadViewModel(LocalPreview())
        compose.setContent {
            PerseidTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DownloadScreen(model, ::library, remember { SnackbarHostState() }) {}
                }
            }
        }
        label(R.string.download_empty_hint).assertExists()
        label(R.string.download_video).assertDoesNotExist()
        compose.runOnIdle { model.paste("https://example.org/fixture") }
        compose.onNodeWithText("Local video fixture").assertExists()
        label(R.string.download_video).assertExists()
        label(R.string.media_audio).performScrollTo().performClick()
        label(R.string.download_audio).assertExists()
    }

    @Test
    fun activeAttentionAndSavedHaveTheirOwnRowsAndCancelCanBeUndone() {
        val running = download("Active video", JobState.Downloading).copy(progress = 37)
        val failed = download("Interrupted video", JobState.Failed).copy(error = DownloadError.CannotResume)
        val saved =
            download("Saved video", JobState.Saved).copy(finishedAt = System.currentTimeMillis(), sizeBytes = 1024)
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controls = remember { DownloadControls(null) { scope } }
            val snackbars = remember { SnackbarHostState() }
            val library = remember { library() }
            PerseidTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DownloadStatus(listOf(running, failed, saved), controls, snackbars) {
                        RecentlySaved(listOf(saved), { library }, snackbars) {}
                    }
                    SnackbarHost(snackbars)
                }
            }
        }
        compose.onNodeWithText("Active video").assertExists()
        label(R.string.download_resume_blocked).assertExists()
        compose.onNodeWithText("Saved video").assertExists()
        val cancel = compose.activity.getString(R.string.download_cancel_action)
        compose.onNodeWithContentDescription(cancel).performScrollTo().performClick()
        label(R.string.download_undo).performScrollTo().performClick()
        compose.onNodeWithContentDescription(cancel).assertExists()
    }

    private fun label(id: Int) = compose.onNodeWithText(compose.activity.getString(id))

    private fun library() = LibraryViewModel((compose.activity.application as PerseidApp).container.library)

    private fun download(
        title: String,
        state: JobState,
    ) = DownloadJob(title, "", MediaType.Video, "", title, null, "", null, 0, state)
}

private class LocalPreview : PreviewEngine {
    override suspend fun prepare() = Unit

    override suspend fun thumbnail(url: String): Bitmap? = null

    override suspend fun preview(url: String): MediaPreview {
        val video = MediaOption(listOf("video"), 1080, MediaSize(1024, false))
        val audio = MediaOption(listOf("audio"), null, MediaSize(256, false))
        return MediaPreview("Local video fixture", options = MediaOptions(listOf(video), audio))
    }
}
