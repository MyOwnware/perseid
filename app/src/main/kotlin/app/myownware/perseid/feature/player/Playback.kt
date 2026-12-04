package app.myownware.perseid.feature.player

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.media3.common.Player
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.engine.MediaType

internal class QueuedMedia(
    val job: DownloadJob,
    val title: String,
)

internal class Playback(
    val player: Player,
    val screenOpen: MutableState<Boolean>,
) {
    fun play(queue: List<QueuedMedia>) {
        val playable = queue.playable()
        if (playable.isEmpty()) return
        player.playQueue(playable)
        if (playable.first().job.type == MediaType.Video) screenOpen.value = true
    }
}

internal val LocalPlayback = staticCompositionLocalOf<Playback?> { null }
