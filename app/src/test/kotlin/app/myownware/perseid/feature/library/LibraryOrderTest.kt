package app.myownware.perseid.feature.library

import androidx.compose.foundation.lazy.LazyListState
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.engine.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryOrderTest {
    private val files = listOf("a", "b", "c", "d").map(::saved)
    private val saves = mutableListOf<List<String>>()
    private val order = LibraryOrder(LazyListState(), saves::add).apply { settle(ids(files)) }

    @Test
    fun movedPutsTheItemAtTheTargetIndexInBothDirections() {
        assertEquals(listOf("b", "c", "a", "d"), listOf("a", "b", "c", "d").moved(0, 2))
        assertEquals(listOf("d", "a", "b", "c"), listOf("a", "b", "c", "d").moved(3, 0))
    }

    @Test
    fun movingUpAndDownSavesTheShiftedOrder() {
        order.shift("c", -1)
        order.shift("a", 1)
        assertEquals(listOf(listOf("a", "c", "b", "d"), listOf("b", "a", "c", "d")), saves)
    }

    @Test
    fun theFirstFileCannotMoveUpNorTheLastDown() {
        order.shift("a", -1)
        order.shift("d", 1)
        assertTrue(saves.isEmpty())
    }

    @Test
    fun storedOrderIsShownWhenNothingIsBeingDragged() {
        assertEquals(files, order.arrange(files))
    }

    private fun ids(list: List<DownloadJob>) = list.map(DownloadJob::id)

    private fun saved(id: String) = DownloadJob(id, "", MediaType.Audio, "", id, null, "", null, 0, JobState.Saved)
}
