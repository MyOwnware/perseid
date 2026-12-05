package app.myownware.perseid.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.downloadTitle
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.LibraryFolder
import app.myownware.perseid.feature.player.resumeTarget

@Composable
internal fun FolderCards(
    folders: List<LibraryFolder>,
    files: List<DownloadJob>,
    onOpen: (LibraryFolder) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(DesignSize.Small),
    ) {
        for (folder in folders) {
            val inFolder = files.filter { it.folderId == folder.id }
            FolderCard(folder, inFolder, Modifier.weight(1f).fillMaxHeight()) { onOpen(folder) }
        }
        repeat(FOLDER_COLUMNS - folders.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun FolderCard(
    folder: LibraryFolder,
    files: List<DownloadJob>,
    modifier: Modifier,
    onOpen: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(colors.surface)
            .clickable(onClick = onOpen)
            .heightIn(min = CARD_MIN_HEIGHT)
            .padding(DesignSize.RowGap),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_folder), contentDescription = null)
            Spacer(Modifier.weight(1f))
            val play = folderPlay(files)
            if (play != null) {
                IconButton(onClick = play, Modifier.size(PLAY_SIZE).background(colors.primary, CircleShape)) {
                    Icon(
                        painterResource(R.drawable.ic_play),
                        stringResource(R.string.library_folder_play_named, folder.name),
                        tint = colors.onPrimary,
                    )
                }
            } else {
                Spacer(Modifier.size(PLAY_SIZE))
            }
        }
        Spacer(Modifier.size(DesignSize.Small))
        Column {
            Text(
                folder.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val details = MaterialTheme.typography.bodySmall
            Text(
                pluralStringResource(R.plurals.library_folder_items, files.size, files.size.toString()),
                style = details,
                color = colors.onSurfaceVariant,
            )
            resumeTitle(files)?.let {
                Text(
                    stringResource(R.string.library_folder_resume, it),
                    style = details,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun resumeTitle(files: List<DownloadJob>): String? {
    if (files.none { it.playedAt != null }) return null
    return files.resumeTarget()?.let { downloadTitle(it) }
}

internal const val FOLDER_COLUMNS = 2
private val PLAY_SIZE = 40.dp
private val CARD_MIN_HEIGHT = 112.dp
