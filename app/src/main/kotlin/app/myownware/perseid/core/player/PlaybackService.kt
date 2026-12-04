package app.myownware.perseid.core.player

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.myownware.perseid.MainActivity
import app.myownware.perseid.PerseidApp
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel

internal class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private var memory: PlaybackMemory? = null
    private val scope = MainScope()

    override fun onCreate() {
        super.onCreate()
        val player = buildPlayer()
        memory = PlaybackMemory(player, (application as PerseidApp).container.playbackHistory, scope)
        memory?.let(player::addListener)
        player.addListener(SpeedMemory(player, getSharedPreferences(PLAYBACK_PREFERENCES, MODE_PRIVATE)))
        val sleep = SleepTimer(scope, ExoSleepTarget(player), ::publishSleep)
        player.addListener(sleep.endOfFileListener())
        val open =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        session =
            MediaSession
                .Builder(this, player)
                .setSessionActivity(open)
                .setCallback(SleepCommands(packageName, sleep))
                .build()
    }

    private fun buildPlayer(): ExoPlayer {
        val audio =
            AudioAttributes
                .Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
        return ExoPlayer
            .Builder(this)
            .setAudioAttributes(audio, true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(SEEK_BACK_MS)
            .setSeekForwardIncrementMs(SEEK_FORWARD_MS)
            .build()
    }

    private fun publishSleep(ends: Long) {
        session?.setSessionExtras(Bundle().apply { putLong(SLEEP_ENDS_KEY, ends) })
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        memory?.saveCurrent()
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}

private const val PLAYBACK_PREFERENCES = "playback"
private const val SEEK_BACK_MS = 10_000L
private const val SEEK_FORWARD_MS = 30_000L
