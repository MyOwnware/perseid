package app.myownware.perseid.feature.download

import app.myownware.perseid.core.download.DownloadCoordinator
import app.myownware.perseid.core.download.PlaylistBatch
import app.myownware.perseid.core.engine.PlaylistSource
import app.myownware.perseid.core.engine.PreviewError
import app.myownware.perseid.core.engine.PreviewFailure
import app.myownware.perseid.core.preferences.Preferences
import app.myownware.perseid.core.report.technicalLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class PlaylistInputs(
    val source: PlaylistSource,
    val savedLinks: suspend () -> List<String>,
    val freeBytes: () -> Long,
)

internal class PlaylistControls(
    private val state: MutableStateFlow<DownloadUiState>,
    private val inputs: PlaylistInputs?,
    private val downloads: (() -> DownloadCoordinator)?,
    private val scope: () -> CoroutineScope,
) {
    val available get() = inputs != null

    fun edit(update: (PlaylistPreview) -> PlaylistPreview) {
        state.update { current ->
            (current.preview as? PlaylistPreview)?.let { current.copy(preview = edited(it, update)) } ?: current
        }
    }

    // A notice describes the choice it was shown for, so a new choice drops it.
    private fun edited(
        old: PlaylistPreview,
        update: (PlaylistPreview) -> PlaylistPreview,
    ): PlaylistPreview {
        val new = update(old)
        val changed = new.selected != old.selected || new.type != old.type || new.quality != old.quality
        return if (changed) new.copy(notice = null) else new
    }

    fun download() {
        val preview = state.value.preview as? PlaylistPreview ?: return
        val chosen = preview.selectedEntries
        if (chosen.isEmpty()) return
        scope().launch {
            val needed = estimatedBytes(chosen, preview.type, preview.quality)
            val free = withContext(Dispatchers.IO) { checkNotNull(inputs).freeBytes() }
            val notice = playlistNotice(chosen.size, needed, free)
            if (notice == null) queue(preview) else edit { it.copy(notice = notice) }
        }
    }

    fun confirm() {
        val preview = state.value.preview as? PlaylistPreview ?: return
        edit { it.copy(notice = null) }
        scope().launch { queue(preview) }
    }

    fun dismissNotice() = edit { it.copy(notice = null) }

    fun queuedShown() = edit { it.copy(queued = null) }

    private suspend fun queue(preview: PlaylistPreview) {
        val chosen = preview.selectedEntries
        val batch =
            PlaylistBatch(
                playlistFolderName(preview.header.title),
                preview.header.owner,
                preview.type,
                preview.quality,
                chosen,
            )
        withContext(Dispatchers.IO) { downloads?.invoke()?.startPlaylist(batch) }
        edit { it.copy(queued = chosen.size) }
    }

    suspend fun load(
        url: String,
        defaults: Preferences,
        prepare: suspend () -> Unit,
    ) {
        val empty = PlaylistPreview(url, defaults.choice, defaults.quality)
        val failure =
            try {
                state.update { it.copy(preview = PreviewState.Preparing) }
                prepare()
                state.update { it.copy(preview = PreviewState.Loading) }
                val saved = checkNotNull(inputs).savedLinks().mapTo(HashSet(), ::mediaKey)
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
}

private fun PreviewFailure?.toPreview(url: String): PreviewState.Failed =
    if (this == null) {
        PreviewState.Failed(PreviewError.NotFound)
    } else {
        PreviewState.Failed(error, technicalLine(cause, listOf(url)))
    }
