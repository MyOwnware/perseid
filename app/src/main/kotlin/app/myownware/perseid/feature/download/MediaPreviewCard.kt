package app.myownware.perseid.feature.download

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.engine.MediaPreview
import app.myownware.perseid.core.locale.formatTimestamp

private const val VIDEO_ASPECT_RATIO = 16f / 9f

@Composable
internal fun MediaPreviewCard(
    media: MediaPreview,
    controls: @Composable () -> Unit,
) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        Column(verticalArrangement = Arrangement.spacedBy(DesignSize.Small)) {
            PreviewImage(media)
            Column(
                Modifier.padding(start = DesignSize.Small, end = DesignSize.Small, bottom = DesignSize.Small),
                verticalArrangement = Arrangement.spacedBy(DesignSize.Small),
            ) {
                Text(
                    media.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                media.author?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                controls()
            }
        }
    }
}

@Composable
private fun PreviewImage(media: MediaPreview) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(VIDEO_ASPECT_RATIO)
            .clip(MaterialTheme.shapes.small)
            .background(colors.surface),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = media.thumbnail
        if (bitmap == null) {
            Icon(painterResource(R.drawable.ic_movie), contentDescription = null, tint = colors.onSurfaceVariant)
        } else {
            Image(
                bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        media.durationSeconds?.let { seconds ->
            Text(
                formatTimestamp(seconds),
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(DesignSize.Small)
                    .background(Color.Black, MaterialTheme.shapes.extraSmall)
                    .padding(DesignSize.Tiny),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
