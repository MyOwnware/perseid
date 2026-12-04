package app.myownware.perseid.feature.player

import android.content.ComponentName
import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.myownware.perseid.core.player.PlaybackService
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException

@Composable
internal fun rememberMediaController(onExtras: (Bundle) -> Unit): MediaController? {
    val context = LocalContext.current.applicationContext
    var controller by remember { mutableStateOf<MediaController?>(null) }
    val publish by rememberUpdatedState(onExtras)
    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val listener =
            object : MediaController.Listener {
                override fun onExtrasChanged(
                    controller: MediaController,
                    extras: Bundle,
                ) = publish(extras)
            }
        val future = MediaController.Builder(context, token).setListener(listener).buildAsync()
        future.addListener({
            try {
                controller = future.get().also { publish(it.sessionExtras) }
            } catch (failure: ExecutionException) {
                Log.w(PLAYER_TAG, "Could not connect to the playback service", failure)
            } catch (_: CancellationException) {
                // The screen left before the connection finished.
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            controller = null
            MediaController.releaseFuture(future)
        }
    }
    return controller
}

private const val PLAYER_TAG = "PerseidPlayer"
