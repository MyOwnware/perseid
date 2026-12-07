package app.myownware.perseid.feature.download

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.scale
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.engine.PlaylistEntry
import app.myownware.perseid.core.engine.Unavailable
import app.myownware.perseid.core.locale.formatTimestamp

@Composable
internal fun PlaylistRow(
    entry: PlaylistEntry,
    checked: Boolean,
    saved: Boolean,
    thumbnails: RowThumbnails,
    onToggle: () -> Unit,
) {
    val reason = entry.unavailable?.let { stringResource(it.label()) }
    val state = stringResource(if (checked) R.string.playlist_selected else R.string.playlist_not_selected)
    val action =
        if (reason == null) {
            Modifier
                .toggleable(checked, role = Role.Checkbox, onValueChange = { onToggle() })
                .semantics { stateDescription = state }
        } else {
            Modifier.semantics(mergeDescendants = true) { disabled() }
        }
    val colors = MaterialTheme.colorScheme
    Column {
        HorizontalDivider(color = colors.outline.copy(alpha = DIVIDER_ALPHA))
        Row(
            action.fillMaxWidth().heightIn(min = ROW_HEIGHT).padding(vertical = DesignSize.Small),
            horizontalArrangement = Arrangement.spacedBy(DesignSize.RowGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = reason == null,
                colors =
                    CheckboxDefaults.colors(
                        checkedColor = colors.onBackground,
                        uncheckedColor = colors.outline,
                        checkmarkColor = colors.background,
                    ),
            )
            RowThumbnail(entry, thumbnails, Modifier.alpha(if (reason == null) 1f else UNAVAILABLE_ALPHA))
            Column(Modifier.weight(1f)) {
                if (reason != null) {
                    Text(reason, color = colors.onSurfaceVariant)
                } else {
                    Text(entry.title ?: entry.url, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (saved) SavedMark()
                }
            }
        }
    }
}

@Composable
private fun SavedMark() {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DesignSize.Tiny)) {
        Icon(painterResource(R.drawable.ic_check), null, Modifier.size(MARK_SIZE), tint = color)
        Text(stringResource(R.string.playlist_saved), color = color, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun RowThumbnail(
    entry: PlaylistEntry,
    thumbnails: RowThumbnails,
    modifier: Modifier,
) {
    val image by produceState<Bitmap?>(null, entry.thumbnailUrl) {
        value = entry.thumbnailUrl?.let { thumbnails.get(it) }
    }
    Box(
        modifier
            .size(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.surface),
    ) {
        image?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        entry.durationSeconds?.let { seconds ->
            Text(
                formatTimestamp(seconds),
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(DesignSize.Tiny)
                    .background(Color.Black, MaterialTheme.shapes.extraSmall)
                    .padding(horizontal = DesignSize.Tiny),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

private fun Unavailable.label(): Int =
    when (this) {
        Unavailable.Private -> R.string.playlist_private
        Unavailable.Deleted -> R.string.playlist_deleted
        Unavailable.MembersOnly -> R.string.playlist_members_only
        Unavailable.NotYet -> R.string.playlist_not_yet
    }

/** Keeps the thumbnails of recently shown rows, scaled down, so scrolling back does not fetch them again. */
internal class RowThumbnails(
    private val load: suspend (String) -> Bitmap?,
) {
    private val cache =
        object : LinkedHashMap<String, Bitmap>(CACHE_SIZE, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>) = size > CACHE_SIZE
        }

    suspend fun get(url: String): Bitmap? =
        synchronized(cache) { cache[url] } ?: load(url)?.let(::forRow)?.also { image ->
            synchronized(cache) { cache[url] = image }
        }
}

private fun forRow(image: Bitmap): Bitmap {
    if (image.width <= ROW_IMAGE_WIDTH) return image
    return image.scale(ROW_IMAGE_WIDTH, image.height * ROW_IMAGE_WIDTH / image.width)
}

private val ROW_HEIGHT = 72.dp
private val THUMBNAIL_WIDTH = 96.dp
private val THUMBNAIL_HEIGHT = 54.dp
private val MARK_SIZE = 16.dp
private const val DIVIDER_ALPHA = 0.3f
private const val UNAVAILABLE_ALPHA = 0.38f
private const val CACHE_SIZE = 120
private const val LOAD_FACTOR = 0.75f
private const val ROW_IMAGE_WIDTH = 288
