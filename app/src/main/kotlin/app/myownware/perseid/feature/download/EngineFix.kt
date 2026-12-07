package app.myownware.perseid.feature.download

import app.myownware.perseid.core.engine.EngineControl
import app.myownware.perseid.core.engine.EngineProblem
import app.myownware.perseid.core.engine.EngineSelection
import app.myownware.perseid.core.engine.EngineUpdateFailure
import app.myownware.perseid.core.engine.shouldInstallBundled
import com.yausername.youtubedl_android.YoutubeDLException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

internal sealed interface FixTarget {
    data object Preview : FixTarget

    data class Download(
        val id: String,
    ) : FixTarget
}

internal enum class FixStatus { Idle, Updating, Waiting, UpToDate, Failed }

internal data class FixState(
    val target: FixTarget? = null,
    val status: FixStatus = FixStatus.Idle,
    val problem: EngineProblem? = null,
) {
    fun about(other: FixTarget) = target == other && status != FixStatus.Idle
}

/** Updates the engine when the user asks, then retries what failed. Never runs on its own. */
internal class EngineFix(
    private val engine: () -> EngineControl,
    private val scope: () -> CoroutineScope,
    private val retry: (FixTarget) -> Unit,
) {
    private val mutableState = MutableStateFlow(FixState())
    val state = mutableState.asStateFlow()
    private var operation: Job? = null

    fun update(target: FixTarget) {
        if (operation?.isActive == true) return
        mutableState.value = FixState(target, FixStatus.Updating)
        operation =
            scope().launch {
                val problem =
                    try {
                        if (!installLatest(target)) return@launch
                        null
                    } catch (failure: EngineUpdateFailure) {
                        failure.problem
                    } catch (_: IOException) {
                        EngineProblem.Network
                    } catch (_: YoutubeDLException) {
                        EngineProblem.Storage
                    }
                if (problem == null) {
                    mutableState.value = FixState()
                    retry(target)
                } else {
                    mutableState.value = FixState(target, FixStatus.Failed, problem)
                }
            }
    }

    suspend fun engineVersion(): String = engine().installed().current

    fun dismiss() {
        operation?.cancel()
        mutableState.value = FixState()
    }

    private suspend fun installLatest(target: FixTarget): Boolean {
        val control = engine()
        val active = control.installed()
        val latest = control.available()
        if (!shouldInstallBundled(active.current, latest)) {
            mutableState.value = FixState(target, FixStatus.UpToDate)
            return false
        }
        val waiting = { mutableState.value = FixState(target, FixStatus.Waiting) }
        switchTo(control, active, latest, waiting)
        return true
    }

    // A newer copy kept on the phone after going back is reused instead of downloaded again.
    private suspend fun switchTo(
        control: EngineControl,
        active: EngineSelection,
        latest: String,
        waiting: () -> Unit,
    ): EngineSelection = if (active.previous == latest) control.restore(waiting) else control.update(latest, waiting)
}
