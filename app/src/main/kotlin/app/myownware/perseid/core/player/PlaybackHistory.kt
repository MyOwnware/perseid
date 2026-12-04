package app.myownware.perseid.core.player

import app.myownware.perseid.core.download.PlaybackDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

internal const val RESUME_MS_KEY = "app.myownware.perseid.RESUME_MS"
internal const val DURATION_MS_KEY = "app.myownware.perseid.DURATION_MS"

/** Where the next play should start: 0 for the beginning, null once the file was played to the end. */
internal fun resumePoint(
    positionMs: Long,
    durationMs: Long,
): Long? =
    when {
        durationMs > 0 && durationMs - positionMs < FINISHED_WINDOW_MS -> null
        positionMs < RESTART_WINDOW_MS -> 0
        else -> positionMs
    }

internal class PlaybackHistory(
    private val dao: PlaybackDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    // Outlives the playback service so the last save still lands while it shuts down.
    private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val latest = ConcurrentHashMap<String, Long>()

    fun save(
        id: String,
        positionMs: Long?,
        durationMs: Long,
    ) {
        latest[id] = positionMs ?: 0
        val at = clock()
        val seconds = (durationMs / MILLIS_PER_SECOND).takeIf { durationMs > 0 }
        writes.launch { dao.savePlayback(id, positionMs, at, seconds) }
    }

    fun startOf(
        id: String,
        stored: Long?,
    ): Long = latest[id] ?: stored ?: 0
}

private const val RESTART_WINDOW_MS = 3_000L
private const val FINISHED_WINDOW_MS = 5_000L
private const val MILLIS_PER_SECOND = 1000
