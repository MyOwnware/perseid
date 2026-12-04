package app.myownware.perseid.core.player

import android.app.PendingIntent
import android.content.Intent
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
        val audio =
            AudioAttributes
                .Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
        val player =
            ExoPlayer
                .Builder(this)
                .setAudioAttributes(audio, true)
                .setHandleAudioBecomingNoisy(true)
                .build()
        val history = (application as PerseidApp).container.playbackHistory
        memory = PlaybackMemory(player, history, scope).also(player::addListener)
        val open =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        session = MediaSession.Builder(this, player).setSessionActivity(open).build()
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
