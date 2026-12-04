package app.myownware.perseid.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.Player

@Composable
internal fun PlayerHost(content: @Composable () -> Unit) {
    val player = rememberMediaController()
    val screenOpen = rememberSaveable { mutableStateOf(false) }
    val playback = remember(player) { player?.let { Playback(it, screenOpen) } }
    CompositionLocalProvider(LocalPlayback provides playback) {
        Box {
            content()
            val item = playback?.let { playingItem(it.player) }
            if (playback != null && item != null && screenOpen.value) {
                PlayerScreen(playback.player, item) { screenOpen.value = false }
            }
        }
    }
}

@Composable
internal fun PlayerBar() {
    val playback = LocalPlayback.current ?: return
    val item = playingItem(playback.player) ?: return
    MiniPlayer(playback.player, item) { playback.screenOpen.value = true }
}

// MediaController only accepts calls on the main thread, where DisposableEffect registers and removes listeners.
@Composable
private fun playingItem(player: Player): MediaItem? {
    var item by remember(player) { mutableStateOf(player.currentMediaItem) }
    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onEvents(
                    player: Player,
                    events: Player.Events,
                ) {
                    item = player.currentMediaItem
                }
            }
        player.addListener(listener)
        item = player.currentMediaItem
        onDispose { player.removeListener(listener) }
    }
    return item
}
