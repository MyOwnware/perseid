package app.myownware.perseid.core.player

import android.content.SharedPreferences
import android.os.Bundle
import androidx.core.content.edit
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

// Only the app's own screens may set the sleep timer, not other apps that reach the media session.
internal class SleepCommands(
    private val ownPackage: String,
    private val sleep: SleepTimer,
) : MediaSession.Callback {
    @androidx.annotation.OptIn(UnstableApi::class)
    override fun onConnectAsync(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): ListenableFuture<MediaSession.ConnectionResult> {
        val accepted = MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
        if (controller.packageName != ownPackage) return Futures.immediateFuture(accepted.build())
        val commands =
            accepted
                .build()
                .availableSessionCommands
                .buildUpon()
                .add(SessionCommand(SLEEP_COMMAND, Bundle.EMPTY))
                .build()
        return Futures.immediateFuture(accepted.setAvailableSessionCommands(commands).build())
    }

    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle,
    ): ListenableFuture<SessionResult> {
        if (customCommand.customAction != SLEEP_COMMAND) {
            return super.onCustomCommand(session, controller, customCommand, args)
        }
        sleep.set(args.getLong(SLEEP_MINUTES_KEY))
        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
    }
}

internal class ExoSleepTarget(
    private val player: ExoPlayer,
) : SleepTarget {
    override fun pause() = player.pause()

    @androidx.annotation.OptIn(UnstableApi::class)
    override fun pauseAtEndOfFile(enabled: Boolean) {
        player.pauseAtEndOfMediaItems = enabled
    }
}

internal fun SleepTimer.endOfFileListener() =
    object : Player.Listener {
        override fun onPlayWhenReadyChanged(
            playWhenReady: Boolean,
            reason: Int,
        ) {
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) cancel()
        }
    }

internal class SpeedMemory(
    player: Player,
    private val storage: SharedPreferences,
) : Player.Listener {
    init {
        player.setPlaybackSpeed(storage.getFloat(SPEED_KEY, 1f))
    }

    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
        storage.edit { putFloat(SPEED_KEY, playbackParameters.speed) }
    }
}

private const val SPEED_KEY = "speed"
