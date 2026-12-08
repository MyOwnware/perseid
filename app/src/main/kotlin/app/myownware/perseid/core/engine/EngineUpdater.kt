package app.myownware.perseid.core.engine

import android.content.Context
import app.myownware.perseid.core.download.hasConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

internal interface EngineControl {
    /** The engine in use after the last read, update or rollback, wherever it was started. */
    val active: StateFlow<EngineSelection?>

    suspend fun installed(): EngineSelection

    suspend fun available(): String

    suspend fun update(
        version: String,
        waiting: () -> Unit,
    ): EngineSelection

    suspend fun restore(waiting: () -> Unit): EngineSelection
}

internal class EngineUpdater(
    private val context: Context,
    private val execution: Mutex,
    private val engineChanged: () -> Unit,
) : EngineControl {
    private val updates = Mutex()
    private val inUse = MutableStateFlow<EngineSelection?>(null)
    override val active = inUse.asStateFlow()
    private val remote by lazy {
        EngineRelease(context.assets.open("engine/yt-dlp-public.key").use { it.readBytes() })
    }

    override suspend fun installed(): EngineSelection =
        runInterruptible(Dispatchers.IO) {
            if (updates.tryLock()) {
                try {
                    clearUpdateCache()
                } finally {
                    updates.unlock()
                }
            }
            BundledEngine.prepare(context)
        }.published()

    override suspend fun available(): String = network { remote.latest() }

    override suspend fun update(
        version: String,
        waiting: () -> Unit,
    ): EngineSelection =
        withContext(Dispatchers.IO) {
            updates.withLock {
                clearUpdateCache()
                val file = File.createTempFile("engine-", ".tmp", context.cacheDir)
                try {
                    network { remote.download(version, file) }
                    whenIdle(execution, waiting) {
                        runInterruptible { BundledEngine.activate(context, version, file) }
                    }.also { engineChanged() }
                        .published()
                } finally {
                    file.delete()
                }
            }
        }

    private fun EngineSelection.published() = also { inUse.value = it }

    private fun clearUpdateCache() {
        context.cacheDir
            .listFiles { file -> file.name.startsWith("engine-") && file.name.endsWith(".tmp") }
            ?.forEach { it.delete() }
    }

    override suspend fun restore(waiting: () -> Unit): EngineSelection =
        withContext(Dispatchers.IO) {
            whenIdle(execution, waiting) { runInterruptible { BundledEngine.restore(context) } }
                .also { engineChanged() }
                .published()
        }

    private suspend fun <T> network(block: () -> T): T =
        runInterruptible(Dispatchers.IO) {
            if (!context.hasConnection()) throw EngineUpdateFailure(EngineProblem.Offline)
            try {
                block()
            } catch (failure: java.io.IOException) {
                if (!context.hasConnection()) throw EngineUpdateFailure(EngineProblem.Offline)
                throw failure
            }
        }
}

internal suspend fun <T> whenIdle(
    execution: Mutex,
    waiting: () -> Unit,
    action: suspend () -> T,
): T {
    if (execution.isLocked) waiting()
    return execution.withLock {
        coroutineContext.ensureActive()
        action()
    }
}
