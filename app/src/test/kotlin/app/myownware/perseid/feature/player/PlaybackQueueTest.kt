package app.myownware.perseid.feature.player

import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.engine.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackQueueTest {
    @Test
    fun queueKeepsOnlySavedFilesInOrder() {
        val first = queued("first", JobState.Saved, "content://media/1")
        val downloading = queued("downloading", JobState.Downloading, null)
        val missingFile = queued("missing", JobState.Saved, null)
        val second = queued("second", JobState.Saved, "content://media/2")

        assertEquals(listOf(first, second), listOf(first, downloading, missingFile, second).playable())
    }

    @Test
    fun seekFractionStaysInRangeAndHandlesUnknownDuration() {
        assertEquals(0.25f, seekFraction(positionMs = 30_000, durationMs = 120_000))
        assertEquals(1f, seekFraction(positionMs = 130_000, durationMs = 120_000))
        assertEquals(0f, seekFraction(positionMs = 5_000, durationMs = 0))
    }

    @Test
    fun folderStartsAtTheFirstFileWhenNothingWasPlayed() {
        val files = listOf(saved("a"), saved("b"))

        assertEquals("a", files.resumeTarget()?.id)
        assertNull(emptyList<DownloadJob>().resumeTarget())
    }

    @Test
    fun folderContinuesTheFileLeftHalfway() {
        val files = listOf(saved("a", playbackMs = null, playedAt = 1), saved("b", playbackMs = 600_000, playedAt = 2))

        assertEquals("b", files.resumeTarget()?.id)
    }

    @Test
    fun folderMovesOnAfterAFinishedFile() {
        val files =
            listOf(saved("a", playbackMs = null, playedAt = 5), saved("b"), saved("c", playbackMs = 1, playedAt = 1))

        assertEquals("b", files.resumeTarget()?.id)
    }

    @Test
    fun folderWrapsAroundAfterTheLastFileFinished() {
        val files = listOf(saved("a"), saved("b", playbackMs = null, playedAt = 3))

        assertEquals("a", files.resumeTarget()?.id)
    }

    @Test
    fun playedFractionNeedsAStartedFileWithAKnownDuration() {
        assertEquals(0.5f, saved("a", playbackMs = 30_000).copy(durationSeconds = 60).playedFraction())
        assertNull(saved("a", playbackMs = 0).copy(durationSeconds = 60).playedFraction())
        assertNull(saved("a", playbackMs = 30_000).playedFraction())
    }

    private fun saved(
        id: String,
        playbackMs: Long? = null,
        playedAt: Long? = null,
    ) = queued(id, JobState.Saved, "content://media/$id").job.copy(playbackMs = playbackMs, playedAt = playedAt)

    private fun queued(
        id: String,
        state: JobState,
        uri: String?,
    ) = QueuedMedia(
        DownloadJob(
            id = id,
            url = "",
            type = MediaType.Audio,
            formatIds = "",
            title = id,
            thumbnailPath = null,
            stagingPath = "",
            merge = null,
            createdAt = 0,
            state = state,
            contentUri = uri,
        ),
        title = id,
    )
}
