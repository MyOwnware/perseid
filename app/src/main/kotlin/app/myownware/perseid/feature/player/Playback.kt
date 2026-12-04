package app.myownware.perseid.feature.player

import android.os.Bundle
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.player.SLEEP_COMMAND
import app.myownware.perseid.core.player.SLEEP_MINUTES_KEY

internal class QueuedMedia(
    val job: DownloadJob,
    val title: String,
)

internal class Playback(
    val player: MediaController,
    val screenOpen: MutableState<Boolean>,
    val sleepEnds: State<Long>,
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

    fun setSleep(minutes: Long) {
        val args = Bundle().apply { putLong(SLEEP_MINUTES_KEY, minutes) }
        player.sendCustomCommand(SessionCommand(SLEEP_COMMAND, Bundle.EMPTY), args)
    }
}

internal val LocalPlayback = staticCompositionLocalOf<Playback?> { null }
