package app.myownware.perseid.feature.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.PrimaryButton
import app.myownware.perseid.core.design.SecondaryButton
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.locale.formatFileSize

/** The download button stays below the list, with the messages that belong to it. */
@Composable
internal fun PlaylistBar(
    preview: PlaylistPreview,
    model: DownloadViewModel,
    snackbars: SnackbarHostState,
) {
    val playlist = model.playlist
    val start = downloadAction { playlist.download() }
    QueuedMessage(preview.queued, snackbars, playlist::queuedShown)
    val warning = preview.notice as? PlaylistNotice.LowSpace
    if (warning == null) DownloadBar(preview, start) else SpaceWarning(warning, playlist)
    (preview.notice as? PlaylistNotice.Confirm)?.let { ConfirmDialog(it.count, playlist) }
}

@Composable
private fun DownloadBar(
    preview: PlaylistPreview,
    onDownload: () -> Unit,
) {
    val count = preview.selected.size
    val label =
        when (preview.type) {
            MediaType.Video -> R.plurals.playlist_download_video
            MediaType.Audio -> R.plurals.playlist_download_audio
        }
    PrimaryButton(
        label = pluralStringResource(label, count, count.toString()),
        onClick = onDownload,
        modifier = Modifier.padding(vertical = DesignSize.RowGap).fillMaxWidth(),
        enabled = count > 0,
        icon = R.drawable.ic_download,
    )
}

@Composable
private fun SpaceWarning(
    warning: PlaylistNotice.LowSpace,
    playlist: PlaylistControls,
) {
    val context = LocalContext.current
    val needed = formatFileSize(context, warning.needed)
    val free = formatFileSize(context, warning.free)
    val downloadAnyway = downloadAction(playlist::confirm)
    Column(
        Modifier
            .padding(vertical = DesignSize.RowGap)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(DesignSize.Small),
    ) {
        Text(stringResource(R.string.playlist_low_space, needed, free), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(DesignSize.Small)) {
            val selectFewer = stringResource(R.string.playlist_select_fewer)
            SecondaryButton(selectFewer, playlist::dismissNotice, Modifier.weight(1f))
            PrimaryButton(stringResource(R.string.playlist_download_anyway), downloadAnyway, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ConfirmDialog(
    count: Int,
    playlist: PlaylistControls,
) {
    val colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
    AlertDialog(
        onDismissRequest = playlist::dismissNotice,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(pluralStringResource(R.plurals.playlist_confirm_title, count, count.toString())) },
        text = { Text(stringResource(R.string.playlist_confirm_message)) },
        confirmButton = {
            TextButton(onClick = playlist::confirm, colors = colors) {
                Text(stringResource(R.string.playlist_confirm_download))
            }
        },
        dismissButton = {
            TextButton(onClick = playlist::dismissNotice, colors = colors) {
                Text(stringResource(R.string.download_cancel_restart))
            }
        },
    )
}

@Composable
private fun QueuedMessage(
    queued: Int?,
    snackbars: SnackbarHostState,
    onShown: () -> Unit,
) {
    val message = queued?.let { pluralStringResource(R.plurals.playlist_queued, it, it.toString()) }
    LaunchedEffect(queued) {
        if (message == null) return@LaunchedEffect
        try {
            snackbars.showSnackbar(message)
        } finally {
            onShown()
        }
    }
}
