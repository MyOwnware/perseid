package app.myownware.perseid.feature.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.myownware.perseid.core.engine.EngineControl
import app.myownware.perseid.core.engine.MediaPreview
import app.myownware.perseid.core.engine.PreviewEngine
import app.myownware.perseid.core.engine.PreviewError
import app.myownware.perseid.core.engine.PreviewFailure
import app.myownware.perseid.core.engine.previewTimeoutMillis
import app.myownware.perseid.core.preferences.Preferences
import app.myownware.perseid.core.preferences.ShareChoice
import app.myownware.perseid.core.report.technicalLine
import app.myownware.perseid.feature.download.EngineFix
import app.myownware.perseid.feature.download.PreviewState
import app.myownware.perseid.feature.download.firstSharedLink
import app.myownware.perseid.feature.download.isPlaylistLink
import app.myownware.perseid.feature.download.singleVideoForMix
import app.myownware.perseid.feature.download.siteName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

internal sealed interface ShareOutcome {
    data object Queued : ShareOutcome

    data class Options(
        val url: String,
    ) : ShareOutcome
}

internal data class ShareState(
    val url: String? = null,
    val site: String? = null,
    val media: MediaPreview? = null,
    val invalid: Boolean = false,
    val failure: PreviewState.Failed? = null,
    val remember: Boolean = false,
    val outcome: ShareOutcome? = null,
    // A remembered choice or a playlist finishes without showing the sheet.
    val sheet: Boolean = false,
)

internal class ShareViewModel(
    private val engine: PreviewEngine,
    private val preferences: () -> Preferences,
    private val rememberChoice: (ShareChoice) -> Unit,
    private val queue: suspend (url: String, site: String, defaults: Preferences) -> Unit,
    private val scope: CoroutineScope? = null,
    engineControl: (() -> EngineControl)? = null,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ShareState())
    val state = mutableState.asStateFlow()
    private var details: Job? = null
    val engineFix =
        engineControl?.let { control ->
            EngineFix(control, { scope ?: viewModelScope }) {
                state.value.url
                    ?.takeIf { state.value.failure != null }
                    ?.let(::loadDetails)
            }
        }

    fun accept(text: String?) {
        details?.cancel()
        val url = text?.let(::firstSharedLink)?.let(::singleVideoForMix)
        if (url == null) {
            mutableState.value = ShareState(invalid = true, sheet = true)
            return
        }
        val choice = if (isPlaylistLink(url)) ShareChoice.ChooseOptions else preferences().share
        mutableState.value = ShareState(url, siteName(url), sheet = choice == ShareChoice.Ask)
        when (choice) {
            ShareChoice.Ask -> loadDetails(url)
            ShareChoice.DownloadNow -> queueNow()
            ShareChoice.ChooseOptions -> finish(ShareOutcome.Options(url))
        }
    }

    fun setRemember(remember: Boolean) {
        mutableState.update { it.copy(remember = remember) }
    }

    fun downloadNow() {
        if (state.value.remember) rememberChoice(ShareChoice.DownloadNow)
        queueNow()
    }

    fun chooseOptions() {
        val url = state.value.url ?: return
        if (state.value.remember) rememberChoice(ShareChoice.ChooseOptions)
        finish(ShareOutcome.Options(url))
    }

    private fun queueNow() {
        val current = state.value
        val url = current.url ?: return
        details?.cancel()
        // The sheet closes once the job is saved, so the share survives the app being stopped.
        (scope ?: viewModelScope).launch {
            queue(url, checkNotNull(current.site), preferences())
            finish(ShareOutcome.Queued)
        }
    }

    private fun loadDetails(url: String) {
        mutableState.update { if (it.url == url) it.copy(failure = null) else it }
        details =
            (scope ?: viewModelScope).launch {
                try {
                    val media =
                        withTimeout(previewTimeoutMillis(url)) {
                            engine.prepare()
                            engine.preview(url)
                        }
                    showDetails(url, media)
                    val thumbnail = media.thumbnailUrl?.let { engine.thumbnail(it) } ?: return@launch
                    showDetails(url, media.copy(thumbnail = thumbnail))
                } catch (_: TimeoutCancellationException) {
                    showFailure(url, PreviewState.Failed(PreviewError.Unknown))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: PreviewFailure) {
                    // Some sites only show that a link is a playlist once it is read.
                    if (failure.error == PreviewError.Playlist) {
                        finish(ShareOutcome.Options(url))
                    } else {
                        showFailure(url, PreviewState.Failed(failure.error, technicalLine(failure.cause, listOf(url))))
                    }
                } catch (_: Exception) {
                    showFailure(url, PreviewState.Failed(PreviewError.Unknown))
                }
            }
    }

    private fun showFailure(
        url: String,
        failure: PreviewState.Failed,
    ) {
        mutableState.update { if (it.url == url && it.media == null) it.copy(failure = failure) else it }
    }

    private fun showDetails(
        url: String,
        media: MediaPreview,
    ) {
        mutableState.update { if (it.url == url) it.copy(media = media) else it }
    }

    private fun finish(outcome: ShareOutcome) {
        mutableState.update { it.copy(outcome = outcome) }
    }
}
