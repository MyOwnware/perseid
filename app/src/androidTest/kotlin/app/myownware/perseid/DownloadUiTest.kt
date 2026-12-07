package app.myownware.perseid

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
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
import app.myownware.perseid.core.engine.PreviewError
import app.myownware.perseid.core.engine.PreviewFailure
import app.myownware.perseid.core.locale.formatFileSize
import app.myownware.perseid.feature.download.DownloadControls
import app.myownware.perseid.feature.download.DownloadScreen
import app.myownware.perseid.feature.download.DownloadStatus
import app.myownware.perseid.feature.download.DownloadViewModel
import app.myownware.perseid.feature.download.RecentlySaved
import app.myownware.perseid.feature.library.LibraryViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.util.Locale

@RunWith(Parameterized::class)
class DownloadUiTest(
    private val language: String,
) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var localized: Context

    @Before
    fun setupLocale() {
        val activity = compose.activity
        val configuration = Configuration(activity.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(language))
        localized = activity.createConfigurationContext(configuration)
    }

    @Test
    fun emptyThenLoadedPreviewShowsTheSelectedDownloadType() {
        val model = DownloadViewModel(LocalPreview())
        compose.setContent {
            LocalizedTheme {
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
    fun unknownVideoResolutionShowsOriginalWithSizeWhenAvailable() {
        val model =
            DownloadViewModel(
                LocalPreview(
                    listOf(
                        MediaOption(listOf("unsized"), null, null),
                        MediaOption(listOf("sized"), null, MediaSize(128, false)),
                    ),
                ),
            )
        compose.setContent {
            LocalizedTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DownloadScreen(model, ::library, remember { SnackbarHostState() }) {}
                }
            }
        }
        compose.runOnIdle { model.paste("https://example.org/fixture") }
        val original = localized.getString(R.string.media_original)
        val separator = localized.getString(R.string.preview_metadata_separator)
        val sized = original + separator + formatFileSize(localized, 128)
        compose.onNodeWithText(sized).performScrollTo().assertExists()
        label(R.string.download_quality).performClick()
        label(R.string.media_original).performClick()
        label(R.string.media_original).assertExists()
        compose.onNodeWithText(sized).assertDoesNotExist()
    }

    @Test
    fun byteCountsUseLocalizedPlurals() {
        val expected =
            when (language) {
                "fr" -> listOf("0 octet", "1 octet", "2 octets", "3 octets")
                "ar" -> listOf("0 بايت", "1 بايت", "2 بايتان", "3 بايتات")
                else -> listOf("0 bytes", "1 byte", "2 bytes", "3 bytes")
            }
        assertEquals(expected, (0L..3L).map { formatFileSize(localized, it) })
    }

    @Test
    fun invalidLinkThenPreparingLoadingAndOfflinePreview() {
        val preparing = CompletableDeferred<Unit>()
        val loading = CompletableDeferred<Unit>()
        val model =
            DownloadViewModel(
                object : PreviewEngine {
                    override suspend fun prepare() = preparing.await()

                    override suspend fun thumbnail(url: String): Bitmap? = null

                    override suspend fun preview(url: String): MediaPreview {
                        loading.await()
                        throw PreviewFailure(PreviewError.Offline)
                    }
                },
            )
        compose.setContent {
            LocalizedTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DownloadScreen(model, ::library, remember { SnackbarHostState() }) {}
                }
            }
        }
        compose.runOnIdle { model.paste("invalid") }
        label(R.string.preview_invalid).assertExists()
        compose.runOnIdle { model.paste("https://example.org/fixture") }
        label(R.string.preview_preparing).assertExists()
        compose.runOnIdle { preparing.complete(Unit) }
        label(R.string.preview_loading).assertExists()
        compose.runOnIdle { loading.complete(Unit) }
        label(R.string.preview_offline).assertExists()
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
            LocalizedTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DownloadStatus(listOf(running, failed, saved), controls, null, snackbars) {
                        RecentlySaved(listOf(saved), { library }, snackbars) {}
                    }
                    SnackbarHost(snackbars)
                }
            }
        }
        compose.onNodeWithText("Active video").assertExists()
        label(R.string.download_resume_blocked).assertExists()
        compose.onNodeWithText("Saved video").assertExists()
        val cancel = localized.getString(R.string.download_cancel_action)
        compose.onNodeWithContentDescription(cancel).performScrollTo().performClick()
        label(R.string.download_undo).performScrollTo().performClick()
        compose.onNodeWithContentDescription(cancel).assertExists()
    }

    @Test
    fun transferStatesShowTheirOwnStatus() {
        val states =
            mapOf(
                JobState.Queued to R.string.download_queued,
                JobState.Downloading to R.string.download_running,
                JobState.Merging to R.string.download_merging,
                JobState.Publishing to R.string.download_publishing,
                JobState.Pausing to R.string.download_pausing,
                JobState.Paused to R.string.download_paused,
                JobState.AndroidPaused to R.string.download_android_attention,
                JobState.Waiting to R.string.download_waiting,
                JobState.Retrying to R.string.download_retrying,
                JobState.Cancelling to R.string.download_cancelling,
            )
        val job = mutableStateOf(download("Transfer fixture", JobState.Queued))
        compose.setContent {
            val scope = rememberCoroutineScope()
            val controls = remember { DownloadControls(null) { scope } }
            val snackbars = remember { SnackbarHostState() }
            LocalizedTheme {
                DownloadStatus(listOf(job.value), controls, null, snackbars) {}
            }
        }
        for ((state, text) in states) {
            compose.runOnIdle { job.value = job.value.copy(state = state) }
            val status = localized.getString(text)
            compose.onNodeWithText(status, substring = state == JobState.Downloading).assertExists()
        }
    }

    @Composable
    private fun LocalizedTheme(content: @Composable () -> Unit) {
        val results = checkNotNull(LocalActivityResultRegistryOwner.current)
        CompositionLocalProvider(
            LocalContext provides localized,
            LocalConfiguration provides localized.resources.configuration,
            LocalResources provides localized.resources,
            LocalActivityResultRegistryOwner provides results,
            LocalLayoutDirection provides if (language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
        ) {
            PerseidTheme(content = content)
        }
    }

    private fun label(id: Int) = compose.onNodeWithText(localized.getString(id))

    private fun library(): LibraryViewModel {
        val container = (compose.activity.application as PerseidApp).container
        return LibraryViewModel(container.library, container.folders)
    }

    private fun download(
        title: String,
        state: JobState,
    ) = DownloadJob(title, "", MediaType.Video, "", title, null, "", null, 0, state)

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun locales() = listOf(arrayOf("en"), arrayOf("fr"), arrayOf("ar"))
    }
}

private class LocalPreview(
    private val videos: List<MediaOption> = listOf(MediaOption(listOf("video"), 1080, MediaSize(1024, false))),
) : PreviewEngine {
    override suspend fun prepare() = Unit

    override suspend fun thumbnail(url: String): Bitmap? = null

    override suspend fun preview(url: String): MediaPreview {
        val audio = MediaOption(listOf("audio"), null, MediaSize(256, false))
        return MediaPreview("Local video fixture", options = MediaOptions(videos, audio))
    }
}
