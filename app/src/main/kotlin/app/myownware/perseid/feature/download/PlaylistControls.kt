package app.myownware.perseid.feature.download

import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.PlaylistSource
import app.myownware.perseid.core.engine.PreviewError
import app.myownware.perseid.core.engine.PreviewFailure
import app.myownware.perseid.core.preferences.Preferences
import app.myownware.perseid.core.preferences.VideoQuality
import app.myownware.perseid.core.report.technicalLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal class PlaylistInputs(
    val source: PlaylistSource,
    val savedLinks: suspend () -> List<String>,
)

internal class PlaylistControls(
    private val state: MutableStateFlow<DownloadUiState>,
) {
    fun selectType(type: MediaType) = change { it.copy(type = type) }

    fun selectQuality(quality: VideoQuality) = change { it.copy(quality = quality) }

    fun toggle(url: String) = change { it.toggle(url) }

    fun selectAll() = change { it.selectAll() }

    fun selectNone() = change { it.selectNone() }

    suspend fun load(
        url: String,
        inputs: PlaylistInputs,
        defaults: Preferences,
        prepare: suspend () -> Unit,
    ) {
        val empty = PlaylistPreview(url, defaults.choice, defaults.quality)
        val failure =
            try {
                state.update { it.copy(preview = PreviewState.Preparing) }
                prepare()
                state.update { it.copy(preview = PreviewState.Loading) }
                val saved = inputs.savedLinks().mapTo(HashSet(), ::mediaKey)
                inputs.source.list(url).collect { line ->
                    state.update { current ->
                        val listed = current.preview as? PlaylistPreview ?: empty
                        current.copy(preview = listed.withLine(line) { mediaKey(it) in saved })
                    }
                }
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: PreviewFailure) {
                failure
            } catch (_: Exception) {
                PreviewFailure(PreviewError.Unknown)
            }
        // Entries already listed stay usable even when the rest of the playlist could not be read.
        state.update { current ->
            val listed = current.preview as? PlaylistPreview
            current.copy(preview = listed?.copy(loading = false) ?: failure.toPreview(url))
        }
    }

    private fun change(update: (PlaylistPreview) -> PlaylistPreview) {
        state.update { current ->
            (current.preview as? PlaylistPreview)?.let { current.copy(preview = update(it)) } ?: current
        }
    }
}

private fun PreviewFailure?.toPreview(url: String): PreviewState.Failed =
    if (this == null) {
        PreviewState.Failed(PreviewError.NotFound)
    } else {
        PreviewState.Failed(error, technicalLine(cause, listOf(url)))
    }
