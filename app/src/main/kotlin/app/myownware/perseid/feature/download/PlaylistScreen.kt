package app.myownware.perseid.feature.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.text.BidiFormatter
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.ErrorMessage
import app.myownware.perseid.core.design.MediaChoice
import app.myownware.perseid.core.design.MediaChoiceControl
import app.myownware.perseid.core.design.PrimaryButton
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.locale.formatFileSize
import app.myownware.perseid.core.locale.formatTotalDuration
import app.myownware.perseid.core.preferences.VideoQuality
import app.myownware.perseid.feature.settings.qualityLabel

internal fun LazyListScope.playlistItems(
    preview: PlaylistPreview,
    model: DownloadViewModel,
) {
    val playlist = model.playlist
    item(contentType = "header") {
        Box(Modifier.padding(top = DesignSize.Section)) { PlaylistHeaderCard(preview, model) }
    }
    item(contentType = "selection") { SelectionBar(preview, playlist) }
    items(preview.entries, key = { it.url }, contentType = { "entry" }) { entry ->
        PlaylistRow(entry, entry.url in preview.selected, entry.url in preview.saved, model.rowThumbnails) {
            playlist.edit { it.toggle(entry.url) }
        }
    }
    if (preview.loading) item(contentType = "loading") { LoadingMore() }
}

@Composable
private fun PlaylistHeaderCard(
    preview: PlaylistPreview,
    model: DownloadViewModel,
) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(DesignSize.RowGap), verticalArrangement = Arrangement.spacedBy(DesignSize.Small)) {
            Text(
                preview.header.title ?: siteName(preview.url),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(playlistMeta(preview), color = MaterialTheme.colorScheme.onSurfaceVariant)
            MediaChoiceControl(
                choice = if (preview.type == MediaType.Video) MediaChoice.Video else MediaChoice.Audio,
                onChoice = { model.selectType(if (it == MediaChoice.Video) MediaType.Video else MediaType.Audio) },
                modifier = Modifier.fillMaxWidth(),
            )
            if (preview.type == MediaType.Video) {
                QualityPicker(preview.quality) { quality -> model.playlist.edit { it.copy(quality = quality) } }
            }
        }
    }
}

@Composable
private fun playlistMeta(preview: PlaylistPreview): String {
    val locale = LocalConfiguration.current.locales[0]
    val listed = preview.entries.size
    val count =
        if (preview.loading && preview.header.count == null) {
            pluralStringResource(R.plurals.playlist_videos_so_far, listed, listed.toString())
        } else {
            val total = preview.header.count ?: listed
            pluralStringResource(R.plurals.playlist_videos, total, total.toString())
        }
    val duration = preview.totalSeconds?.takeUnless { preview.loading }?.let { formatTotalDuration(locale, it) }
    val bidi = BidiFormatter.getInstance(locale)
    return listOfNotNull(preview.header.owner, count, duration)
        .joinToString(stringResource(R.string.preview_metadata_separator)) { bidi.unicodeWrap(it) }
}

@Composable
private fun QualityPicker(
    quality: VideoQuality,
    onSelect: (VideoQuality) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = DesignSize.TouchTarget),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        ) {
            Text(qualityLabel(quality), Modifier.weight(1f))
            Icon(painterResource(R.drawable.ic_expand_more), contentDescription = null)
        }
        DropdownMenu(open, { open = false }) {
            QualityOrder.forEach { option ->
                DropdownMenuItem(text = { Text(qualityLabel(option)) }, onClick = {
                    onSelect(option)
                    open = false
                })
            }
        }
    }
}

@Composable
private fun SelectionBar(
    preview: PlaylistPreview,
    playlist: PlaylistControls,
) {
    val selected = preview.selected.size
    val total = preview.entries.size
    Row(
        Modifier.fillMaxWidth().padding(top = DesignSize.Small).heightIn(min = DesignSize.TouchTarget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            pluralStringResource(R.plurals.playlist_selected_count, selected, selected.toString(), total.toString()),
            Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val all = preview.allSelected
        TextButton(
            onClick = { playlist.edit { if (all) it.selectNone() else it.selectAll() } },
            modifier = Modifier.heightIn(min = DesignSize.TouchTarget),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        ) {
            Text(stringResource(if (all) R.string.playlist_select_none else R.string.playlist_select_all))
        }
    }
}

@Composable
private fun LoadingMore() {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = DIVIDER_ALPHA))
        Row(
            Modifier.fillMaxWidth().padding(vertical = DesignSize.Section),
            horizontalArrangement = Arrangement.spacedBy(DesignSize.RowGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(DesignSize.Icon),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                strokeWidth = 2.dp,
            )
            Text(stringResource(R.string.playlist_loading_more), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val QualityOrder = listOf(VideoQuality.Best, VideoQuality.UpTo1080, VideoQuality.UpTo720, VideoQuality.UpTo480)
private const val DIVIDER_ALPHA = 0.3f
