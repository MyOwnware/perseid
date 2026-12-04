package app.myownware.perseid.feature.player

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignMotion
import app.myownware.perseid.core.design.DesignSize
import kotlinx.coroutines.delay

private class Skip(
    val forward: Boolean,
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun VideoSurface(
    player: Player,
    modifier: Modifier,
    onTap: () -> Unit,
) {
    val tap by rememberUpdatedState(onTap)
    var skip by remember { mutableStateOf<Skip?>(null) }
    val label = stringResource(R.string.player_toggle_controls)
    Box(
        modifier
            .semantics { onClick(label) { tap().let { true } } }
            .pointerInput(player) {
                // The timeline runs left to right in every language, so the left half always goes back.
                detectTapGestures(onTap = { tap() }, onDoubleTap = { offset ->
                    val forward = offset.x > size.width / 2
                    if (forward) player.seekForward() else player.seekBack()
                    skip = Skip(forward)
                })
            },
    ) {
        ContentFrame(player = player, modifier = Modifier.fillMaxSize())
        SkipFeedback(skip) { skip = null }
    }
}

@Composable
private fun BoxScope.SkipFeedback(
    skip: Skip?,
    onDone: () -> Unit,
) {
    LaunchedEffect(skip) {
        if (skip != null) {
            delay(SKIP_FEEDBACK_MS)
            onDone()
        }
    }
    val forward = skip?.forward ?: false
    AnimatedVisibility(
        visible = skip != null,
        modifier = Modifier.align(if (forward) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft),
        enter = fadeIn(tween(DesignMotion.SELECTION_MILLIS)),
        exit = fadeOut(tween(DesignMotion.STATE_MILLIS)),
    ) {
        Icon(
            painterResource(if (forward) R.drawable.ic_forward_30 else R.drawable.ic_replay_10),
            contentDescription = null,
            Modifier
                .padding(horizontal = 48.dp)
                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                .padding(DesignSize.Section)
                .size(32.dp),
            tint = Color.White,
        )
    }
}

// Rotating recreates the activity, so the lock is only released when the video really closes.
@Composable
internal fun rememberScreenRotation(): () -> Unit {
    val activity = LocalActivity.current ?: return {}
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    DisposableEffect(activity) {
        onDispose {
            if (!activity.isChangingConfigurations) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }
    val next =
        if (landscape) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    return { activity.requestedOrientation = next }
}

private const val SKIP_FEEDBACK_MS = 600L
