package app.myownware.perseid.core.engine

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class EngineStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun discardsEngineScratchButPreservesOtherCacheFiles() {
        val cache = folder.newFolder("cache")
        val legacy = File(cache, "tmpabcd1234.js").apply { writeText("interrupted challenge") }
        val formats = File(cache, "tmp1234abcd.tmp.part-Frag1").apply { writeText("interrupted format probe") }
        val cookies = File(cache, "yt_dlpabcd1234").apply { mkdir() }
        val update = File(cache, "engine-update.tmp").apply { writeText("active update") }
        val staleScratch = File(cache, "yt-dlp-scratch").apply { mkdir() }
        File(staleScratch, "nested").apply { mkdir() }.resolve("leftover").writeText("interrupted process")

        val scratch = prepareEngineScratch(cache)
        assertEquals(emptyList<String>(), scratch.list()?.asList())
        assertFalse(legacy.exists())
        assertFalse(formats.exists())
        assertFalse(cookies.exists())
        assertEquals("active update", update.readText())

        File(scratch, "challenge.js").writeText("engine scratch")
        clearEngineScratch(scratch)
        assertFalse(scratch.exists())
        assertEquals("active update", update.readText())
    }

    @Test
    fun restorePersistsAcrossReopenAndRetainsTheOtherVersion() {
        val directory = folder.newFolder("engine")
        val wrapper = folder.newFolder("wrapper")
        val active = File(wrapper, "yt-dlp")
        val store = EngineStore(directory, active)
        val old = "2025.11.12"
        val current = "2026.10.26"
        store.save(old, "old".byteInputStream())
        store.save(current, "current".byteInputStream())
        store.select(EngineSelection(current, old, current))
        assertEquals("current", active.readText())
        store.restore { true }
        store.save("2026.9.1", "unused".byteInputStream())
        File(directory, "pending-selection.tmp").writeText("interrupted")
        File(wrapper, "pending-link.tmp").writeText("interrupted")
        val restarted = EngineStore(directory, active)
        restarted.recover()
        assertEquals(setOf("selection", "release-$old", "release-$current"), directory.list().orEmpty().toSet())
        assertEquals(listOf("yt-dlp"), wrapper.list()?.asList())
        val selected = requireNotNull(restarted.selection())
        assertEquals(EngineSelection(old, current, current), selected)
        restarted.sync(selected)
        assertEquals("old", active.readText())
        restarted.restore { true }
        assertEquals("current", active.readText())
    }

    @Test
    fun aNewVersionThatDoesNotStartIsDroppedAndTheWorkingOneStays() {
        val (store, active) = twoVersions(current = OLD, other = null)
        store.save(NEW, "new".byteInputStream())
        val failure =
            assertThrows(EngineUpdateFailure::class.java) {
                store.switchTo(EngineSelection(NEW, OLD, BUNDLE)) { it == OLD }
            }
        assertEquals(EngineProblem.Startup, failure.problem)
        assertEquals(EngineSelection(OLD, null, BUNDLE), store.selection())
        assertEquals("old", active.readText())
    }

    @Test
    fun goingBackToAVersionThatDoesNotStartKeepsTheCurrentOne() {
        val (store, active) = twoVersions(current = NEW, other = OLD)
        assertThrows(EngineUpdateFailure::class.java) { store.restore { it == NEW } }
        assertEquals(EngineSelection(NEW, null, BUNDLE), store.selection())
        assertEquals("new", active.readText())
    }

    @Test
    fun goingBackAndForthSwapsTheTwoVersionsAfterEachStartTest() {
        val (store, active) = twoVersions(current = NEW, other = OLD)
        val tested = mutableListOf<String>()
        store.restore { tested.add(it) }
        assertEquals(EngineSelection(OLD, NEW, BUNDLE), store.selection())
        assertEquals("old", active.readText())
        store.restore { tested.add(it) }
        assertEquals(EngineSelection(NEW, OLD, BUNDLE), store.selection())
        assertEquals("new", active.readText())
        assertEquals(listOf(OLD, NEW), tested)
    }

    private fun twoVersions(
        current: String,
        other: String?,
    ): Pair<EngineStore, File> {
        val active = File(folder.newFolder("wrapper"), "yt-dlp")
        val store = EngineStore(folder.newFolder("engine"), active)
        store.save(OLD, "old".byteInputStream())
        store.save(NEW, "new".byteInputStream())
        store.select(EngineSelection(current, other, BUNDLE))
        return store to active
    }

    @Test
    fun activationWaitsUntilTheDownloadReleasesItsLock() =
        runBlocking {
            val execution = Mutex(locked = true)
            val waiting = CompletableDeferred<Unit>()
            val activated = CompletableDeferred<Unit>()
            val operation = launch { whenIdle(execution, { waiting.complete(Unit) }) { activated.complete(Unit) } }
            waiting.await()
            assertFalse(activated.isCompleted)
            execution.unlock()
            operation.join()
            activated.await()
        }
}

private const val OLD = "2026.11.23"
private const val NEW = "2026.12.06"
private const val BUNDLE = "1:2026.11.23"
