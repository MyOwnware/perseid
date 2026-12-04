package app.myownware.perseid.core.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val SLEEP_COMMAND = "app.myownware.perseid.SLEEP"
internal const val SLEEP_MINUTES_KEY = "app.myownware.perseid.SLEEP_MINUTES"
internal const val SLEEP_ENDS_KEY = "app.myownware.perseid.SLEEP_ENDS"

/** Sleep minutes, and the published end, meaning "pause when the current file ends". */
internal const val SLEEP_END_OF_FILE = -1L
internal const val SLEEP_OFF = 0L

/** Publishes [SLEEP_OFF], [SLEEP_END_OF_FILE] or the time in epoch milliseconds when playback pauses. */
internal class SleepTimer(
    private val scope: CoroutineScope,
    private val player: SleepTarget,
    private val publish: (Long) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
    private val minuteMs: Long = MINUTE_MS,
) {
    private var countdown: Job? = null

    fun set(minutes: Long) {
        reset()
        when {
            minutes == SLEEP_END_OF_FILE -> {
                player.pauseAtEndOfFile(true)
                publish(SLEEP_END_OF_FILE)
            }

            minutes > 0 -> {
                val length = minutes * minuteMs
                countdown =
                    scope.launch {
                        delay(length)
                        player.pause()
                        this@SleepTimer.cancel()
                    }
                publish(clock() + length)
            }

            else -> {
                publish(SLEEP_OFF)
            }
        }
    }

    fun cancel() {
        reset()
        publish(SLEEP_OFF)
    }

    private fun reset() {
        countdown?.cancel()
        countdown = null
        player.pauseAtEndOfFile(false)
    }
}

internal interface SleepTarget {
    fun pause()

    fun pauseAtEndOfFile(enabled: Boolean)
}

private const val MINUTE_MS = 60_000L
