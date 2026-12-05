package app.myownware.perseid.feature.library

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.util.Size
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignMotion
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.downloadTitle
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.LibraryFolder
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.locale.formatFileSize
import app.myownware.perseid.core.locale.ltrToken
import app.myownware.perseid.feature.player.playedFraction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun LibraryRow(
    item: DownloadJob,
    actions: LibraryRowActions,
    showSavedCheck: Boolean = false,
    handle: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = DesignSize.Tiny),
        horizontalArrangement = Arrangement.spacedBy(DesignSize.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = DesignSize.TouchTarget)
                .combinedClickable(
                    onClickLabel = stringResource(R.string.download_open),
                    onLongClickLabel = stringResource(R.string.library_folder_move),
                    onLongClick = actions.move,
                    onClick = actions.open,
                ),
            horizontalArrangement = Arrangement.spacedBy(DesignSize.Small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LibraryThumbnail(item, showSavedCheck)
            Column {
                Text(
                    downloadTitle(item),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                LibraryMetadata(item)
            }
        }
        IconButton(onClick = actions.share, modifier = Modifier.size(DesignSize.TouchTarget)) {
            Icon(painterResource(R.drawable.ic_share), stringResource(R.string.download_share))
        }
        IconButton(onClick = actions.delete, modifier = Modifier.size(DesignSize.TouchTarget)) {
            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.library_delete))
        }
        handle?.invoke()
    }
}

@Composable
private fun LibraryThumbnail(
    item: DownloadJob,
    showSavedCheck: Boolean,
) {
    val resolver = LocalContext.current.contentResolver
    val thumbnail by produceState<ImageBitmap?>(null, item.thumbnailPath, item.contentUri) {
        value =
            withContext(Dispatchers.IO) {
                val preview = item.thumbnailPath?.let(BitmapFactory::decodeFile)
                preview?.asImageBitmap() ?: item.contentUri?.let { savedThumbnail(resolver, it) }
            }
    }
    Box(
        Modifier
            .size(width = 64.dp, height = 36.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        val image = thumbnail
        if (image == null) {
            val icon = if (item.type == MediaType.Video) R.drawable.ic_movie else R.drawable.ic_headphones
            Icon(painterResource(icon), contentDescription = null)
        } else {
            Image(image, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        PlaybackProgress(item)
        if (showSavedCheck) {
            val visible = remember { MutableTransitionState(false).apply { targetState = true } }
            AnimatedVisibility(
                visible,
                Modifier.align(Alignment.BottomStart),
                enter = fadeIn(tween(DesignMotion.STATE_MILLIS)),
            ) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    stringResource(R.string.download_saved),
                    Modifier
                        .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small)
                        .padding(DesignSize.Tiny)
                        .size(12.dp),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.PlaybackProgress(item: DownloadJob) {
    val fraction = item.playedFraction() ?: return
    // A timeline reads left to right in Arabic too, like the player's seek bar.
    Box(
        Modifier
            .align(AbsoluteAlignment.BottomLeft)
            .fillMaxWidth(fraction)
            .height(PROGRESS_HEIGHT)
            .background(MaterialTheme.colorScheme.primary),
    )
}

private val PROGRESS_HEIGHT = 3.dp

private fun savedThumbnail(
    resolver: ContentResolver,
    uri: String,
): ImageBitmap? =
    try {
        resolver.loadThumbnail(uri.toUri(), Size(THUMBNAIL_WIDTH_PX, THUMBNAIL_HEIGHT_PX), null).asImageBitmap()
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

private const val THUMBNAIL_WIDTH_PX = 192
private const val THUMBNAIL_HEIGHT_PX = 108

@Composable
private fun LibraryMetadata(item: DownloadJob) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val type = stringResource(if (item.type == MediaType.Video) R.string.media_video else R.string.media_audio)
    val size = item.sizeBytes?.let { ltrToken(formatFileSize(context, it), locale) }
    val date = item.finishedAt?.let { savedTimestamp(it, locale) }
    val separator = stringResource(R.string.preview_metadata_separator)
    val style = MaterialTheme.typography.bodySmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Text(listOfNotNull(type, size).joinToString(separator), style = style, color = color)
    if (date != null) Text(date, style = style, color = color)
}

private fun savedTimestamp(
    finishedAt: Long,
    locale: Locale,
): String {
    val dateAndTime =
        if (locale.language == "ar") {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT)
        } else {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale)
        }
    return ltrToken(dateAndTime.format(Date(finishedAt)), locale)
}

@Composable
internal fun FolderRow(
    folder: LibraryFolder,
    count: Int,
    onOpen: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = DesignSize.TouchTarget)
            .clickable(onClick = onOpen)
            .padding(vertical = DesignSize.Tiny),
        horizontalArrangement = Arrangement.spacedBy(DesignSize.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 64.dp, height = 36.dp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_folder), contentDescription = null)
        }
        Column(Modifier.weight(1f)) {
            Text(
                folder.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                pluralStringResource(R.plurals.library_folder_items, count, count.toString()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
    }
}
