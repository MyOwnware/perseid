package app.myownware.perseid.core.player

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class PlaybackMemory(
    private val player: Player,
    private val history: PlaybackHistory,
    private val scope: CoroutineScope,
) : Player.Listener {
    private var ticker: Job? = null

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        ticker?.cancel()
        if (isPlaying) {
            // A phone restart gives no warning, so the spot is kept fresh while playing.
            ticker =
                scope.launch {
                    while (isActive) {
                        delay(SAVE_INTERVAL_MS)
                        saveCurrent()
                    }
                }
        } else {
            saveCurrent()
        }
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        val previous = oldPosition.mediaItem ?: return
        if (previous.mediaId == newPosition.mediaItem?.mediaId) return
        val finished = reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
        val duration = previous.durationMs
        history.save(previous.mediaId, if (finished) null else resumePoint(oldPosition.positionMs, duration), duration)
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        if (mediaItem == null || reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) return
        val start = history.startOf(mediaItem.mediaId, mediaItem.storedResumeMs)
        if (start > 0) player.seekTo(start)
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState != Player.STATE_ENDED) return
        player.currentMediaItem?.let { history.save(it.mediaId, null, player.duration) }
    }

    fun saveCurrent() {
        val item = player.currentMediaItem ?: return
        if (player.playbackState == Player.STATE_ENDED) return
        history.save(item.mediaId, resumePoint(player.currentPosition, player.duration), player.duration)
    }
}

private val MediaItem.storedResumeMs: Long?
    get() = mediaMetadata.extras?.getLong(RESUME_MS_KEY, -1)?.takeIf { it >= 0 }

private val MediaItem.durationMs: Long
    get() = mediaMetadata.extras?.getLong(DURATION_MS_KEY, C.TIME_UNSET) ?: C.TIME_UNSET

private const val SAVE_INTERVAL_MS = 5_000L
