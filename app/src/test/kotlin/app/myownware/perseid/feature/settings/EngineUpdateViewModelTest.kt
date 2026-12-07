package app.myownware.perseid.feature.settings

import app.myownware.perseid.core.engine.EngineControl
import app.myownware.perseid.core.engine.EngineProblem
import app.myownware.perseid.core.engine.EngineSelection
import app.myownware.perseid.core.engine.EngineUpdateFailure
import app.myownware.perseid.feature.download.EngineFix
import app.myownware.perseid.feature.download.FixTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineUpdateViewModelTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val engine = FakeEngine()
    private val model = EngineUpdateViewModel(engine, scope) { _, _ -> }

    @After
    fun close() {
        scope.cancel()
    }

    @Test
    fun updatesThenGoesBackThenUsesTheNewerVersionAgain() {
        model.check()
        assertEquals(EngineStatus.Available, model.state.value.status)
        model.confirm()
        assertState(NEW, OLD, EngineStatus.Updated)
        assertFalse(model.state.value.otherIsNewer)

        model.restore()
        assertState(OLD, NEW, EngineStatus.Restored)
        assertTrue(model.state.value.otherIsNewer)

        model.restore()
        assertState(NEW, OLD, EngineStatus.Restored)
        assertEquals(1, engine.downloads)
    }

    @Test
    fun aCheckAfterGoingBackPointsToTheCopyAlreadyOnThePhone() {
        model.check()
        model.confirm()
        model.restore()
        model.check()
        assertEquals(EngineStatus.Available, model.state.value.status)
        assertTrue(model.state.value.availableOnPhone)
    }

    @Test
    fun aNewVersionThatDoesNotStartLeavesTheWorkingOneInUse() {
        engine.starts = false
        model.check()
        model.confirm()
        assertState(OLD, null, EngineStatus.Failed)
        assertEquals(EngineProblem.Startup, model.state.value.problem)
    }

    @Test
    fun anUpdateFromTheRetryFlowShowsInSettingsAtOnce() {
        EngineFix({ engine }, { scope }) {}.update(FixTarget.Preview)
        assertState(NEW, OLD, EngineStatus.Idle)
    }

    @Test
    fun aRollbackStartedElsewhereShowsInSettingsAtOnce() {
        model.check()
        model.confirm()
        scope.launch { engine.restore {} }
        assertState(OLD, NEW, EngineStatus.Updated)
    }

    private fun assertState(
        installed: String,
        other: String?,
        status: EngineStatus,
    ) {
        val state = model.state.value
        assertEquals(installed, state.installed)
        assertEquals(other, state.other)
        assertEquals(status, state.status)
    }
}

private class FakeEngine : EngineControl {
    override val active = MutableStateFlow<EngineSelection?>(null)
    var selection = EngineSelection(OLD, null, "1:$OLD")
        set(value) {
            field = value
            active.value = value
        }
    var starts = true
    var downloads = 0

    override suspend fun installed() = selection

    override suspend fun available() = NEW

    override suspend fun update(
        version: String,
        waiting: () -> Unit,
    ): EngineSelection {
        downloads++
        if (!starts) throw EngineUpdateFailure(EngineProblem.Startup)
        selection = selection.copy(current = version, previous = selection.current)
        return selection
    }

    override suspend fun restore(waiting: () -> Unit): EngineSelection {
        val other = selection.previous ?: return selection
        selection = selection.copy(current = other, previous = selection.current)
        return selection
    }
}

private const val OLD = "2026.11.23"
private const val NEW = "2026.12.06"
