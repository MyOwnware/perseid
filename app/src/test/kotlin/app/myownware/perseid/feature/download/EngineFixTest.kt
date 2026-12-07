package app.myownware.perseid.feature.download

import android.graphics.Bitmap
import app.myownware.perseid.core.engine.EngineControl
import app.myownware.perseid.core.engine.EngineProblem
import app.myownware.perseid.core.engine.EngineSelection
import app.myownware.perseid.core.engine.EngineUpdateFailure
import app.myownware.perseid.core.engine.MediaPreview
import app.myownware.perseid.core.engine.PreviewEngine
import app.myownware.perseid.core.engine.PreviewError
import app.myownware.perseid.core.engine.PreviewFailure
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineFixTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val engine = FakeEngineControl()
    private val retried = mutableListOf<FixTarget>()
    private val fix = EngineFix({ engine }, { scope }, retried::add)

    @After
    fun close() {
        scope.cancel()
    }

    @Test
    fun updatesThenRetriesTheSameTarget() {
        fix.update(FixTarget.Download("job"))
        assertEquals(NEW, engine.selection.current)
        assertEquals(listOf<FixTarget>(FixTarget.Download("job")), retried)
        assertEquals(FixState(), fix.state.value)
    }

    @Test
    fun anEngineAlreadyLatestOffersAReportInsteadOfRetrying() {
        engine.selection = EngineSelection(NEW, null, "1:$NEW")
        fix.update(FixTarget.Preview)
        assertEquals(FixState(FixTarget.Preview, FixStatus.UpToDate), fix.state.value)
        assertEquals(0, engine.downloads)
        assertTrue(retried.isEmpty())
    }

    @Test
    fun aFailedUpdateKeepsTheProblemAndDoesNotRetry() {
        engine.starts = false
        fix.update(FixTarget.Preview)
        assertEquals(FixState(FixTarget.Preview, FixStatus.Failed, EngineProblem.Startup), fix.state.value)
        assertTrue(retried.isEmpty())
    }

    @Test
    fun aNewerCopyAlreadyOnThePhoneIsReusedNotDownloaded() {
        engine.selection = EngineSelection(OLD, NEW, "1:$NEW")
        fix.update(FixTarget.Preview)
        assertEquals(NEW, engine.selection.current)
        assertEquals(0, engine.downloads)
        assertEquals(listOf<FixTarget>(FixTarget.Preview), retried)
    }

    @Test
    fun nothingIsCheckedUntilTheUserAsks() {
        val model = DownloadViewModel(SiteChangedOnce(), scope, engineControl = { engine })
        model.paste(URL)
        assertEquals(PreviewState.Failed(PreviewError.SiteChanged), model.state.value.preview)
        assertEquals(0, engine.checks)
    }

    @Test
    fun aSiteChangedPreviewLoadsAgainAfterTheUpdate() {
        val model = DownloadViewModel(SiteChangedOnce(), scope, engineControl = { engine })
        model.paste(URL)
        checkNotNull(model.engineFix).update(FixTarget.Preview)
        assertEquals(1, engine.checks)
        assertEquals(PreviewState.Ready(MediaPreview("Clip"), URL), model.state.value.preview)
    }

    private class SiteChangedOnce : PreviewEngine {
        private var calls = 0

        override suspend fun prepare() = Unit

        override suspend fun thumbnail(url: String): Bitmap? = null

        override suspend fun preview(url: String): MediaPreview {
            calls++
            if (calls == 1) throw PreviewFailure(PreviewError.SiteChanged)
            return MediaPreview("Clip")
        }
    }
}

private class FakeEngineControl : EngineControl {
    override val active = MutableStateFlow<EngineSelection?>(null)
    var selection = EngineSelection(OLD, null, "1:$OLD")
    var starts = true
    var downloads = 0
    var checks = 0

    override suspend fun installed() = selection

    override suspend fun available(): String {
        checks++
        return NEW
    }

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
        val other = checkNotNull(selection.previous)
        selection = selection.copy(current = other, previous = selection.current)
        return selection
    }
}

private const val URL = "https://example.org/video"
private const val OLD = "2026.11.23"
private const val NEW = "2026.12.06"
