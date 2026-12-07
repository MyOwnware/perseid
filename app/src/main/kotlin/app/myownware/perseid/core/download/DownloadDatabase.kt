package app.myownware.perseid.core.download

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.TrackMerge
import app.myownware.perseid.core.preferences.VideoQuality
import kotlinx.coroutines.flow.Flow

internal enum class JobState {
    Queued,
    Downloading,
    Merging,
    Publishing,
    Cancelling,
    Saved,
    Failed,
    Cancelled,
    Pausing,
    Paused,
    AndroidPaused,
    Waiting,
    Retrying,
}

internal enum class DownloadError {
    NoSpace,
    Offline,
    Refused,
    Merge,
    Save,
    Unknown,
    Transient,
    Expired,
    CannotResume,
    CouldNotStart,
    SignIn,
    NotFound,
    Unsupported,
    SiteChanged,
    Playlist,
}

@Entity(tableName = "downloads")
internal data class DownloadJob(
    @PrimaryKey val id: String,
    val url: String,
    val type: MediaType,
    val formatIds: String,
    val title: String,
    val thumbnailPath: String?,
    val stagingPath: String,
    val merge: TrackMerge?,
    val createdAt: Long,
    val state: JobState = JobState.Queued,
    val progress: Int = 0,
    val speed: Long? = null,
    val eta: Long? = null,
    val contentUri: String? = null,
    val mimeType: String? = null,
    val finishedAt: Long? = null,
    val error: DownloadError? = null,
    @ColumnInfo(defaultValue = "0") val retries: Int = 0,
    val author: String? = null,
    val durationSeconds: Long? = null,
    val sizeBytes: Long? = null,
    val folderId: Long? = null,
    val playbackMs: Long? = null,
    val playedAt: Long? = null,
    val position: Long? = null,
    val quality: VideoQuality? = null,
    val errorDetail: String? = null,
    val subfolder: String? = null,
    // Rows queued together from one playlist share a batch, which groups their notification.
    val batchId: String? = null,
) {
    // A shared link queued with "Download now" has no formats until the job reads the link.
    val needsFormats get() = formatIds.isEmpty() && quality != null

    val canCancel get() = state !in setOf(JobState.Publishing, JobState.Cancelling, JobState.Saved, JobState.Cancelled)
    val active
        get() = state in ActiveStates
}

@Dao
internal interface SharedLinkDao {
    @Update(entity = DownloadJob::class)
    suspend fun resolve(formats: ResolvedFormats)
}

@Dao
internal interface ErrorDetailDao {
    @Query("UPDATE downloads SET errorDetail = :detail WHERE id = :id AND state = 'Failed'")
    suspend fun record(
        id: String,
        detail: String,
    )
}

/** The columns a shared link fills in once the job has read it. */
internal data class ResolvedFormats(
    val id: String,
    val type: MediaType,
    val formatIds: String,
    val title: String,
    val merge: TrackMerge?,
    val author: String?,
    val durationSeconds: Long?,
    val thumbnailPath: String?,
)

private val ActiveStates =
    setOf(
        JobState.Queued,
        JobState.Downloading,
        JobState.Merging,
        JobState.Publishing,
        JobState.Cancelling,
    )

@Dao
internal abstract class DownloadDao {
    @Query(
        """SELECT * FROM downloads WHERE state NOT IN ('Saved', 'Failed', 'Cancelled')
            OR rowid IN (SELECT rowid FROM downloads WHERE state = 'Saved' ORDER BY finishedAt DESC, rowid DESC LIMIT 3)
            OR state = 'Failed'
            ORDER BY state IN ('Saved', 'Failed'), rowid""",
    )
    abstract fun queue(): Flow<List<DownloadJob>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    abstract fun observe(id: String): Flow<DownloadJob?>

    @Insert
    abstract suspend fun insert(job: DownloadJob)

    @Query(
        "UPDATE downloads SET state = :next, speed = NULL, eta = NULL, " +
            "error = CASE WHEN state = 'AndroidPaused' OR :next = 'AndroidPaused' " +
            "THEN :schedulingError ELSE error END " +
            "WHERE state IN (:states) AND (:id IS NULL OR id = :id)",
    )
    abstract suspend fun transitionQueue(
        states: Set<JobState>,
        next: JobState,
        id: String? = null,
        schedulingError: DownloadError? = null,
    ): Int

    @Query(
        "UPDATE downloads SET state = 'Queued', retries = 0, error = NULL, errorDetail = NULL, finishedAt = NULL " +
            "WHERE id = :id AND state IN ('Paused', 'Failed', 'AndroidPaused')",
    )
    abstract suspend fun requeue(id: String): Int

    @Query(
        "UPDATE downloads SET state = :state, error = :error, retries = :retries, " +
            "speed = NULL, eta = NULL, finishedAt = CASE WHEN :state = 'Failed' " +
            "THEN CAST(strftime('%s', 'now') AS INTEGER) * 1000 ELSE NULL END " +
            "WHERE id = :id AND state = :expected",
    )
    abstract suspend fun record(
        id: String,
        expected: JobState,
        state: JobState,
        error: DownloadError?,
        retries: Int,
    )

    @Query(
        "UPDATE downloads SET progress = :progress, speed = :speed, eta = :eta " +
            "WHERE id = :id AND state = 'Downloading'",
    )
    abstract suspend fun progress(
        id: String,
        progress: Int,
        speed: Long?,
        eta: Long?,
    )

    @Query("UPDATE downloads SET state = 'Publishing' WHERE id = :id AND state IN ('Downloading', 'Merging')")
    abstract suspend fun beginPublishing(id: String): Int

    @Query("UPDATE downloads SET contentUri = :uri, mimeType = :mime WHERE id = :id AND state = 'Publishing'")
    abstract suspend fun attachExport(
        id: String,
        uri: String,
        mime: String,
    )

    @Query(
        "UPDATE downloads SET state = 'Saved', progress = 100, contentUri = :uri, mimeType = :mime, " +
            "finishedAt = :at, sizeBytes = :bytes " +
            "WHERE id = :id AND state = 'Publishing'",
    )
    abstract suspend fun saved(
        id: String,
        uri: String,
        mime: String,
        at: Long,
        bytes: Long,
    )
}

@Dao
internal interface StorageDao {
    @Query("SELECT * FROM downloads WHERE state IN ('Failed', 'Cancelled')")
    suspend fun unfinished(): List<DownloadJob>

    @Query("SELECT id FROM downloads")
    suspend fun jobIds(): List<String>

    @Query("SELECT url FROM downloads WHERE state = 'Saved'")
    suspend fun savedLinks(): List<String>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM downloads WHERE state = 'Saved'")
    suspend fun savedBytes(): Long
}

@Entity(tableName = "folders")
internal data class LibraryFolder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Dao
internal abstract class LibraryDao {
    // Files never reordered have no position and stay on top, newest first.
    @Query(
        "SELECT * FROM downloads WHERE state = 'Saved' " +
            "ORDER BY position IS NOT NULL, position, finishedAt DESC, rowid DESC",
    )
    abstract fun library(): Flow<List<DownloadJob>>

    @Query("DELETE FROM downloads WHERE id = :id AND state = 'Saved'")
    abstract suspend fun removeSaved(id: String)

    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE, id")
    abstract fun folders(): Flow<List<LibraryFolder>>

    @Insert
    abstract suspend fun insertFolder(folder: LibraryFolder): Long

    @Query("UPDATE folders SET name = :name WHERE id = :id")
    abstract suspend fun renameFolder(
        id: Long,
        name: String,
    )

    @Transaction
    open suspend fun deleteFolder(id: Long) {
        clearFolder(id)
        removeFolder(id)
    }

    @Query("UPDATE downloads SET folderId = NULL WHERE folderId = :id")
    protected abstract suspend fun clearFolder(id: Long)

    @Query("DELETE FROM folders WHERE id = :id")
    protected abstract suspend fun removeFolder(id: Long)

    @Query(
        "UPDATE downloads SET folderId = :folderId, position = NULL WHERE id = :id AND state = 'Saved' " +
            "AND (:folderId IS NULL OR :folderId IN (SELECT id FROM folders))",
    )
    abstract suspend fun moveToFolder(
        id: String,
        folderId: Long?,
    )

    @Query(
        "UPDATE downloads SET sizeBytes = :bytes, author = COALESCE(author, :author), " +
            "durationSeconds = COALESCE(durationSeconds, :duration) " +
            "WHERE id = :id AND state = 'Saved' AND sizeBytes IS NULL",
    )
    abstract suspend fun fillSavedMetadata(
        id: String,
        bytes: Long,
        author: String?,
        duration: Long?,
    )
}

@Dao
internal interface PlaybackDao {
    @Query(
        "UPDATE downloads SET playbackMs = :positionMs, playedAt = :at, " +
            "durationSeconds = COALESCE(durationSeconds, :durationSeconds) WHERE id = :id AND state = 'Saved'",
    )
    suspend fun savePlayback(
        id: String,
        positionMs: Long?,
        at: Long,
        durationSeconds: Long?,
    )
}

@Dao
internal abstract class OrderDao {
    @Transaction
    open suspend fun reorder(ids: List<String>) {
        ids.forEachIndexed { index, id -> setPosition(id, index.toLong()) }
    }

    @Query("UPDATE downloads SET position = :position WHERE id = :id AND state = 'Saved'")
    protected abstract suspend fun setPosition(
        id: String,
        position: Long,
    )
}

internal suspend fun DownloadDao.transition(
    id: String,
    expected: JobState,
    next: JobState,
): Int = transitionQueue(setOf(expected), next, id)

@Database(
    entities = [DownloadJob::class, LibraryFolder::class],
    version = 9,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
        AutoMigration(from = 8, to = 9),
    ],
)
internal abstract class DownloadDatabase : RoomDatabase() {
    abstract fun downloads(): DownloadDao

    abstract fun sharedLinks(): SharedLinkDao

    abstract fun errorDetails(): ErrorDetailDao

    abstract fun library(): LibraryDao

    abstract fun storage(): StorageDao

    abstract fun playback(): PlaybackDao

    abstract fun order(): OrderDao

    abstract fun playlists(): PlaylistDao
}
