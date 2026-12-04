package app.myownware.perseid.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberProgressStateWithTickInterval
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize

@Composable
internal fun MiniPlayer(
    player: Player,
    item: MediaItem,
    onOpen: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(colors.surface)) {
        HorizontalDivider(color = colors.outline.copy(alpha = 0.3f))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { MiniProgress(player) }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(onClickLabel = stringResource(R.string.player_open), onClick = onOpen)
                .padding(start = DesignSize.Gutter, end = DesignSize.Small),
            horizontalArrangement = Arrangement.spacedBy(DesignSize.RowGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(item.mediaMetadata.artworkUri, item.isVideo, Modifier.size(width = 64.dp, height = 36.dp))
            Text(
                item.title,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            RepeatButton(player)
            PlayPauseButton(player)
            IconButton(onClick = { player.stopAndClear() }) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.player_stop))
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun MiniProgress(player: Player) {
    val progress = rememberProgressStateWithTickInterval(player, MINI_TICK_MS)
    LinearProgressIndicator(
        progress = { seekFraction(progress.currentPositionMs, progress.durationMs) },
        modifier = Modifier.fillMaxWidth().height(2.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surface,
        drawStopIndicator = {},
        gapSize = 0.dp,
    )
}

internal fun Player.stopAndClear() {
    stop()
    clearMediaItems()
}

private const val MINI_TICK_MS = 1000L
