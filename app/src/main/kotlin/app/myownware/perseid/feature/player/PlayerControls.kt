package app.myownware.perseid.feature.player

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberNextButtonState
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import androidx.media3.ui.compose.state.rememberPreviousButtonState
import androidx.media3.ui.compose.state.rememberProgressStateWithTickInterval
import androidx.media3.ui.compose.state.rememberRepeatButtonState
import androidx.media3.ui.compose.state.rememberSeekBackButtonState
import androidx.media3.ui.compose.state.rememberSeekForwardButtonState
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.locale.formatTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun Artwork(
    uri: Uri?,
    video: Boolean,
    modifier: Modifier,
    iconSize: Dp = DesignSize.Icon,
) {
    val artwork by produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) { uri?.path?.let(BitmapFactory::decodeFile)?.asImageBitmap() }
    }
    Box(
        modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        val image = artwork
        if (image == null) {
            val icon = if (video) R.drawable.ic_movie else R.drawable.ic_headphones
            Icon(painterResource(icon), contentDescription = null, Modifier.size(iconSize))
        } else {
            Image(image, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun PlayPauseButton(
    player: Player,
    large: Boolean = false,
) {
    val state = rememberPlayPauseButtonState(player)
    val icon = if (state.showPlay) R.drawable.ic_play else R.drawable.ic_pause_filled
    val label = stringResource(if (state.showPlay) R.string.player_play else R.string.player_pause)
    val colors = MaterialTheme.colorScheme
    val modifier =
        if (large) {
            Modifier.size(PLAY_BUTTON_SIZE).background(colors.primary, CircleShape)
        } else {
            Modifier.size(DesignSize.TouchTarget)
        }
    IconButton(onClick = state::onClick, modifier = modifier, enabled = state.isEnabled) {
        Icon(painterResource(icon), label, tint = if (large) colors.onPrimary else colors.onSurface)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun RepeatButton(player: Player) {
    val state = rememberRepeatButtonState(player, RepeatModes)
    val (icon, label) =
        when (state.repeatModeState) {
            Player.REPEAT_MODE_ONE -> R.drawable.ic_repeat_one to R.string.player_repeat_one
            Player.REPEAT_MODE_ALL -> R.drawable.ic_repeat to R.string.player_repeat_all
            else -> R.drawable.ic_repeat to R.string.player_repeat_off
        }
    val on = state.repeatModeState != Player.REPEAT_MODE_OFF
    val colors = MaterialTheme.colorScheme
    IconButton(onClick = state::onClick, enabled = state.isEnabled) {
        Icon(
            painterResource(icon),
            stringResource(label),
            Modifier
                .background(if (on) colors.primary else Color.Transparent, CircleShape)
                .padding(DesignSize.Tiny),
            tint = if (on) colors.onPrimary else colors.onSurfaceVariant,
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun TransportControls(
    player: Player,
    modifier: Modifier = Modifier,
) {
    val previous = rememberPreviousButtonState(player)
    val back = rememberSeekBackButtonState(player)
    val forward = rememberSeekForwardButtonState(player)
    val next = rememberNextButtonState(player)
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = previous::onClick, enabled = previous.isEnabled) {
            Icon(painterResource(R.drawable.ic_skip_previous), stringResource(R.string.player_previous))
        }
        IconButton(onClick = back::onClick, enabled = back.isEnabled) {
            Icon(painterResource(R.drawable.ic_replay_10), stringResource(R.string.player_seek_back))
        }
        PlayPauseButton(player, large = true)
        IconButton(onClick = forward::onClick, enabled = forward.isEnabled) {
            Icon(painterResource(R.drawable.ic_forward_30), stringResource(R.string.player_seek_forward))
        }
        IconButton(onClick = next::onClick, enabled = next.isEnabled) {
            Icon(painterResource(R.drawable.ic_skip_next), stringResource(R.string.player_next))
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun SeekBar(player: Player) {
    val progress = rememberProgressStateWithTickInterval(player, PROGRESS_TICK_MS)
    var dragging by remember { mutableStateOf<Float?>(null) }
    val duration = progress.durationMs.coerceAtLeast(0)
    val colors = MaterialTheme.colorScheme
    Column {
        Slider(
            value = dragging ?: seekFraction(progress.currentPositionMs, duration),
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { player.seekTo((it * duration).toLong()) }
                dragging = null
            },
            enabled = duration > 0,
            colors =
                SliderDefaults.colors(
                    thumbColor = colors.primary,
                    activeTrackColor = colors.primary,
                    inactiveTrackColor = colors.onSurface.copy(alpha = INACTIVE_TRACK_ALPHA),
                ),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val shown = dragging?.let { (it * duration).toLong() } ?: progress.currentPositionMs
            TimeLabel(shown)
            TimeLabel(duration)
        }
    }
}

@Composable
private fun TimeLabel(ms: Long) {
    Text(
        formatTimestamp(ms.coerceAtLeast(0) / MILLIS_PER_SECOND),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val RepeatModes = listOf(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL, Player.REPEAT_MODE_ONE)
private val PLAY_BUTTON_SIZE = 64.dp
private const val PROGRESS_TICK_MS = 500L
private const val INACTIVE_TRACK_ALPHA = 0.15f
private const val MILLIS_PER_SECOND = 1000
