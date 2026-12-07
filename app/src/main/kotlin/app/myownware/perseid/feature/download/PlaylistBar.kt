package app.myownware.perseid.feature.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.ErrorMessage
import app.myownware.perseid.core.design.PrimaryButton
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
    DownloadBar(preview, start)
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
    Column(
        Modifier.padding(vertical = DesignSize.RowGap),
        verticalArrangement = Arrangement.spacedBy(DesignSize.Small),
    ) {
        (preview.notice as? PlaylistNotice.NoSpace)?.let { NoSpaceMessage(it) }
        PrimaryButton(
            label = pluralStringResource(label, count, count.toString()),
            onClick = onDownload,
            modifier = Modifier.fillMaxWidth(),
            enabled = count > 0,
            icon = R.drawable.ic_download,
        )
    }
}

@Composable
private fun NoSpaceMessage(notice: PlaylistNotice.NoSpace) {
    val context = LocalContext.current
    val needed = formatFileSize(context, notice.needed)
    val free = formatFileSize(context, notice.free)
    ErrorMessage(stringResource(R.string.playlist_no_space, needed, free)) {}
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
