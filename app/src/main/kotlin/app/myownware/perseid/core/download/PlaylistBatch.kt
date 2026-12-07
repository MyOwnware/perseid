package app.myownware.perseid.core.download

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.PlaylistEntry
import app.myownware.perseid.core.preferences.VideoQuality

internal data class PlaylistBatch(
    val folder: String,
    val owner: String?,
    val type: MediaType,
    val quality: VideoQuality,
    val entries: List<PlaylistEntry>,
)

internal data class BatchRow(
    val id: String,
    val state: JobState,
)

internal data class BatchPosition(
    val current: Int,
    val total: Int,
)

internal data class BatchSummary(
    val saved: Int,
    val failed: Int,
)

/** Where [id] stands among the rows of its batch that were not cancelled. */
internal fun batchPosition(
    rows: List<BatchRow>,
    id: String,
): BatchPosition? {
    val counted = rows.filter { it.state != JobState.Cancelled }
    val index = counted.indexOfFirst { it.id == id }
    return if (index < 0) null else BatchPosition(index + 1, counted.size)
}

/** Counts a batch once none of its rows can still finish on their own. */
internal fun batchSummary(rows: List<BatchRow>): BatchSummary? {
    if (rows.any { it.state !in FinishedStates }) return null
    val summary = BatchSummary(rows.count { it.state == JobState.Saved }, rows.count { it.state == JobState.Failed })
    return summary.takeIf { it.saved + it.failed > 0 }
}

private val FinishedStates = setOf(JobState.Saved, JobState.Failed, JobState.Cancelled)

@Dao
internal abstract class PlaylistDao {
    @Transaction
    open suspend fun enqueue(
        folder: String,
        jobs: List<DownloadJob>,
    ) {
        val folderId = folderNamed(folder) ?: insertFolder(LibraryFolder(name = folder))
        insertJobs(jobs.map { it.copy(folderId = folderId) })
    }

    @Query("SELECT id, state FROM downloads WHERE batchId = :batchId ORDER BY rowid")
    abstract suspend fun batch(batchId: String): List<BatchRow>

    @Query("SELECT id FROM folders WHERE name = :name COLLATE NOCASE ORDER BY id LIMIT 1")
    protected abstract suspend fun folderNamed(name: String): Long?

    @Insert
    protected abstract suspend fun insertFolder(folder: LibraryFolder): Long

    @Insert
    protected abstract suspend fun insertJobs(jobs: List<DownloadJob>)
}
