package app.myownware.perseid.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistBatchTest {
    @Test
    fun theNotificationCountsTheCurrentVideoAmongTheBatch() {
        val rows = rows(JobState.Saved, JobState.Saved, JobState.Downloading, JobState.Queued)
        assertEquals(BatchPosition(3, 4), batchPosition(rows, "2"))
        assertEquals(BatchPosition(1, 4), batchPosition(rows, "0"))
    }

    @Test
    fun cancelledVideosLeaveTheCount() {
        val rows = rows(JobState.Saved, JobState.Cancelled, JobState.Downloading, JobState.Queued)
        assertEquals(BatchPosition(2, 3), batchPosition(rows, "2"))
        assertNull(batchPosition(rows, "missing"))
    }

    @Test
    fun aBatchIsSummedUpOnlyOnceNoVideoCanStillFinish() {
        assertNull(batchSummary(rows(JobState.Saved, JobState.Queued)))
        assertNull(batchSummary(rows(JobState.Saved, JobState.Paused)))
        assertNull(batchSummary(rows(JobState.Failed, JobState.Retrying)))
        assertEquals(BatchSummary(2, 1), batchSummary(rows(JobState.Saved, JobState.Failed, JobState.Saved)))
        assertEquals(BatchSummary(1, 0), batchSummary(rows(JobState.Saved, JobState.Cancelled)))
    }

    @Test
    fun aFullyCancelledBatchGetsNoSummary() {
        assertNull(batchSummary(rows(JobState.Cancelled, JobState.Cancelled)))
    }

    private fun rows(vararg states: JobState) = states.mapIndexed { index, state -> BatchRow("$index", state) }
}
