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
    fun play(
        queue: List<QueuedMedia>,
        start: DownloadJob? = null,
    ) {
        val playable = queue.playable()
        val first = playable.firstOrNull { it.job.id == start?.id } ?: playable.firstOrNull() ?: return
        player.playQueue(playable, first.job.id)
        if (first.job.type == MediaType.Video) screenOpen.value = true
    }
}

internal val LocalPlayback = staticCompositionLocalOf<Playback?> { null }
