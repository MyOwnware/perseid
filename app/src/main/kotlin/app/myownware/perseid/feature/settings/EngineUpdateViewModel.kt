package app.myownware.perseid.feature.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.myownware.perseid.BuildConfig
import app.myownware.perseid.core.engine.EngineControl
import app.myownware.perseid.core.engine.EngineProblem
import app.myownware.perseid.core.engine.EngineSelection
import app.myownware.perseid.core.engine.EngineUpdateFailure
import app.myownware.perseid.core.engine.shouldInstallBundled
import com.yausername.youtubedl_android.YoutubeDLException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.coroutines.coroutineContext

internal enum class EngineStatus { Idle, Checking, Available, UpToDate, Updating, Waiting, Updated, Restored, Failed }

internal data class EngineUpdateState(
    val installed: String = BuildConfig.BUNDLED_YT_DLP_VERSION,
    val other: String? = null,
    val available: String? = null,
    val status: EngineStatus = EngineStatus.Idle,
    val problem: EngineProblem? = null,
) {
    val busy get() = status in setOf(EngineStatus.Checking, EngineStatus.Updating, EngineStatus.Waiting)
    val otherIsNewer get() = other != null && shouldInstallBundled(installed, other)
    val availableOnPhone get() = status == EngineStatus.Available && available == other
}

internal class EngineUpdateViewModel(
    private val engine: EngineControl,
    private val scope: CoroutineScope? = null,
    private val log: (EngineProblem, Exception) -> Unit = ::logEngineFailure,
) : ViewModel() {
    private val mutableState = MutableStateFlow(EngineUpdateState())
    val state = mutableState.asStateFlow()
    private var operation: Job? = null

    init {
        (scope ?: viewModelScope).launch { engine.active.filterNotNull().collect(::showInstalled) }
    }

    fun refresh() =
        runOperation(EngineProblem.Storage) {
            showInstalled(engine.installed())
        }

    fun check() {
        if (state.value.status == EngineStatus.Idle) operation?.cancel()
        runOperation(EngineProblem.Network, EngineStatus.Checking) {
            val active = engine.installed()
            showInstalled(active)
            val available = engine.available()
            val newer = shouldInstallBundled(active.current, available)
            val status = if (newer) EngineStatus.Available else EngineStatus.UpToDate
            mutableState.update { it.copy(available = available, status = status) }
        }
    }

    fun confirm() {
        val choice = state.value.takeIf { it.status == EngineStatus.Available }?.available ?: return
        runOperation(EngineProblem.Network, EngineStatus.Updating) {
            showInstalled(engine.update(choice, ::waitForIdle))
            mutableState.update { it.copy(status = EngineStatus.Updated) }
        }
    }

    fun restore() =
        runOperation(EngineProblem.Storage, EngineStatus.Updating) {
            showInstalled(engine.restore(::waitForIdle))
            mutableState.update { it.copy(status = EngineStatus.Restored) }
        }

    fun close() {
        operation?.cancel()
        operation = null
        mutableState.update { it.copy(status = EngineStatus.Idle, problem = null, available = null) }
    }

    private fun waitForIdle() {
        mutableState.update { it.copy(status = EngineStatus.Waiting) }
    }

    private fun showInstalled(selection: EngineSelection) {
        mutableState.update { it.copy(installed = selection.current, other = selection.previous) }
    }

    private fun runOperation(
        fallback: EngineProblem,
        status: EngineStatus = EngineStatus.Idle,
        action: suspend () -> Unit,
    ) {
        if (operation?.isActive == true) return
        mutableState.update { it.copy(status = status, problem = null) }
        operation =
            (scope ?: viewModelScope).launch {
                try {
                    action()
                } catch (failure: EngineUpdateFailure) {
                    if (failure.problem == EngineProblem.Startup) showInstalled(engine.installed())
                    failed(failure.problem, failure)
                } catch (failure: IOException) {
                    failed(fallback, failure)
                } catch (failure: YoutubeDLException) {
                    failed(EngineProblem.Storage, failure)
                }
            }
    }

    private suspend fun failed(
        problem: EngineProblem,
        failure: Exception,
    ) {
        coroutineContext.ensureActive()
        log(problem, failure)
        mutableState.update { it.copy(status = EngineStatus.Failed, problem = problem) }
    }
}

// Release logs stay quiet: the causes can contain URLs and file paths.
private fun logEngineFailure(
    problem: EngineProblem,
    failure: Exception,
) {
    if (BuildConfig.DEBUG) Log.w(ENGINE_TAG, "Engine operation failed: $problem", failure)
}

private const val ENGINE_TAG = "PerseidEngine"
