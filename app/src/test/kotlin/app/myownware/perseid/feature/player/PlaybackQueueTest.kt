package app.myownware.perseid.feature.player

import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.engine.MediaType
import org.junit.Assert.assertEquals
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
