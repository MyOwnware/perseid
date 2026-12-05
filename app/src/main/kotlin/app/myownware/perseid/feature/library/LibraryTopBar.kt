package app.myownware.perseid.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.myownware.perseid.R
import app.myownware.perseid.core.design.PerseidTopBar
import app.myownware.perseid.core.design.downloadTitle
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.LibraryFolder
import app.myownware.perseid.feature.player.LocalPlayback
import app.myownware.perseid.feature.player.QueuedMedia
import app.myownware.perseid.feature.player.playable
import app.myownware.perseid.feature.player.resumeTarget

private enum class FolderDialog { New, Rename, Delete }

@Composable
internal fun LibraryTopBar(
    viewModel: LibraryViewModel,
    title: String,
) {
    val state by viewModel.state.collectAsState()
    val open = state.openFolder
    var dialog by rememberSaveable { mutableStateOf<FolderDialog?>(null) }
    PerseidTopBar(open?.name ?: title, onBack = open?.let { { viewModel.openFolder(null) } }) {
        if (open == null) {
            IconButton(onClick = { dialog = FolderDialog.New }) {
                Icon(painterResource(R.drawable.ic_create_new_folder), stringResource(R.string.library_folder_new))
            }
        } else {
            PlayFolder(state, open)
            FolderMenu(onRename = { dialog = FolderDialog.Rename }, onDelete = { dialog = FolderDialog.Delete })
        }
    }
    val close = { dialog = null }
    when {
        dialog == FolderDialog.New -> {
            FolderNameDialog(state.folders, close) {
                close()
                viewModel.createFolder(it)
            }
        }

        dialog == FolderDialog.Rename && open != null -> {
            FolderNameDialog(state.folders, close, editing = open) {
                close()
                viewModel.renameFolder(open, it)
            }
        }

        dialog == FolderDialog.Delete && open != null -> {
            ConfirmFolderDelete(open, close) {
                close()
                viewModel.deleteFolder(open)
            }
        }
    }
}

@Composable
private fun PlayFolder(
    state: LibraryUiState,
    folder: LibraryFolder,
) {
    val play = folderPlay(state.downloads.orEmpty().visibleIn(folder, state.filter, "")) ?: return
    IconButton(onClick = play) {
        Icon(painterResource(R.drawable.ic_play), stringResource(R.string.library_folder_play))
    }
}

/** Plays the folder from where it was left, or null when nothing in it can play here. */
@Composable
internal fun folderPlay(items: List<DownloadJob>): (() -> Unit)? {
    val playback = LocalPlayback.current
    val queue = items.map { QueuedMedia(it, downloadTitle(it)) }.playable()
    return if (playback == null || queue.isEmpty()) null else ({ playback.play(queue, items.resumeTarget()) })
}

@Composable
private fun FolderMenu(
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.library_folder_options))
        }
        DropdownMenu(expanded, { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.library_folder_rename)) }, onClick = {
                expanded = false
                onRename()
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.library_delete)) }, onClick = {
                expanded = false
                onDelete()
            })
        }
    }
}
