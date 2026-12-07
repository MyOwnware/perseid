package app.myownware.perseid.core.download

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.scale
import androidx.room.withTransaction
import app.myownware.perseid.core.engine.DownloadRequest
import app.myownware.perseid.core.engine.PlaylistEntry
import app.myownware.perseid.core.preferences.VideoQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

internal class DownloadCoordinator(
    private val context: Context,
    private val database: DownloadDatabase,
) {
    private val dao = database.downloads()
    private val notifications = DownloadNotifications(context)
    private val scheduler = downloadScheduler(context)
    private val scheduling = Mutex()
    internal val execution = Mutex()
    val queue = dao.queue()
    val storage = UnfinishedStorage(context, database, scheduling)

    /** A [quality] without format IDs makes the job read the link and pick formats itself. */
    suspend fun start(
        request: DownloadRequest,
        thumbnail: Bitmap?,
        quality: VideoQuality? = null,
    ) {
        withContext(NonCancellable + Dispatchers.IO) {
            scheduling.withLock {
                dao.enqueue(context, request, thumbnail, quality)
                schedule()
            }
        }
    }

    suspend fun startPlaylist(batch: PlaylistBatch) {
        withContext(NonCancellable + Dispatchers.IO) {
            scheduling.withLock {
                val batchId = UUID.randomUUID().toString()
                val jobs = batch.entries.map { entry -> playlistJob(context, batch, entry, batchId) }
                database.playlists().enqueue(batch.folder, jobs)
                schedule()
            }
        }
    }

    suspend fun pause(id: String) {
        changeState(id) { state ->
            when (state) {
                JobState.Downloading, JobState.Merging -> JobState.Pausing
                JobState.Waiting, JobState.Retrying -> JobState.Paused
                else -> null
            }
        }
    }

    suspend fun resume(
        id: String,
        restart: Boolean = false,
    ) {
        withContext(NonCancellable + Dispatchers.IO) {
            scheduling.withLock {
                val job = dao.observe(id).first() ?: return@withLock
                if (job.requiresRestart != restart || dao.requeue(id) != 1) return@withLock
                try {
                    if (restart) preserveAttempt(job)
                    schedule()
                } catch (_: IOException) {
                    dao.record(id, JobState.Queued, JobState.Failed, DownloadError.CannotResume, 0)
                }
            }
        }
    }

    suspend fun cancel(id: String) {
        withContext(NonCancellable + Dispatchers.IO) {
            database.withTransaction {
                val job = dao.observe(id).first() ?: return@withTransaction
                if (!job.canCancel) return@withTransaction
                when (job.state) {
                    JobState.Downloading, JobState.Merging, JobState.Pausing -> {
                        dao.transition(id, job.state, JobState.Cancelling)
                    }

                    else -> {
                        deletePendingExport(context.contentResolver, job.contentUri)
                        File(job.stagingPath).deleteRecursively()
                        dao.transition(id, job.state, JobState.Cancelled)
                    }
                }
            }
        }
    }

    suspend fun reconcile() {
        withContext(NonCancellable + Dispatchers.IO) {
            scheduling.withLock {
                val pending = scheduler.pending()
                if (!pending && execution.tryLock()) {
                    try {
                        settleInterruptedActions(context, dao)
                        storage.removeOrphans()
                    } finally {
                        execution.unlock()
                    }
                }
                val recovered = dao.transitionQueue(setOf(JobState.AndroidPaused), JobState.Queued)
                if (recovered > 0) notifications.clearAndroidPause()
                if ((!pending || recovered > 0) && queue.first().any { it.state in RecoverableStates }) schedule()
            }
        }
    }

    suspend fun next(
        jobId: Int?,
        finished: () -> Unit,
    ): DownloadJob? =
        scheduling.withLock {
            val job = queue.first().firstOrNull { it.state in RecoverableStates }
            if (job == null) {
                if (jobId != null) scheduler.finishing(jobId)
                finished()
            }
            job
        }

    suspend fun interrupted(
        lostConnection: Boolean = false,
        jobId: Int? = null,
    ) {
        scheduling.withLock {
            if (lostConnection) {
                dao.transitionQueue(setOf(JobState.Downloading, JobState.Merging), JobState.Waiting)
            } else {
                if (jobId != null) scheduler.finishing(jobId)
                pauseForAndroid(dao, notifications)
            }
        }
    }

    private suspend fun changeState(
        id: String,
        next: (JobState) -> JobState?,
    ) {
        database.withTransaction {
            val current = dao.observe(id).first()?.state ?: return@withTransaction
            next(current)?.let { dao.transition(id, current, it) }
        }
    }

    private suspend fun schedule() {
        if (!scheduler.schedule()) pauseForAndroid(dao, notifications, DownloadError.CouldNotStart)
    }
}

internal suspend fun settleInterruptedActions(
    context: Context,
    dao: DownloadDao,
) {
    for (job in dao.queue().first()) {
        if (job.state == JobState.Pausing || job.state == JobState.Cancelling) settleUserAction(context, dao, job.id)
    }
}

internal suspend fun settleUserAction(
    context: Context,
    dao: DownloadDao,
    id: String,
) {
    val job = dao.observe(id).first() ?: return
    when (job.state) {
        JobState.Pausing -> {
            dao.transition(id, JobState.Pausing, JobState.Paused)
        }

        JobState.Cancelling -> {
            deletePendingExport(context.contentResolver, job.contentUri)
            File(job.stagingPath).deleteRecursively()
            dao.transition(id, JobState.Cancelling, JobState.Cancelled)
        }

        else -> {
            return
        }
    }
}

private suspend fun DownloadDao.enqueue(
    context: Context,
    request: DownloadRequest,
    thumbnail: Bitmap?,
    quality: VideoQuality?,
) {
    val id = UUID.randomUUID()
    val staging = File(context.noBackupFilesDir, "transfers/$id")
    val image = thumbnail?.let { saveThumbnail(context, id.toString(), it) }
    insert(request.toJob(id, staging, image, quality))
}

private fun playlistJob(
    context: Context,
    batch: PlaylistBatch,
    entry: PlaylistEntry,
    batchId: String,
): DownloadJob {
    val id = UUID.randomUUID().toString()
    return DownloadJob(
        id,
        entry.url,
        batch.type,
        "",
        entry.title ?: entry.url,
        null,
        File(context.noBackupFilesDir, "transfers/$id").path,
        null,
        System.currentTimeMillis(),
        author = batch.owner,
        durationSeconds = entry.durationSeconds,
        quality = batch.quality,
        subfolder = batch.folder,
        batchId = batchId,
    )
}

private fun DownloadRequest.toJob(
    id: UUID,
    staging: File,
    image: File?,
    quality: VideoQuality?,
): DownloadJob =
    DownloadJob(
        id.toString(),
        url,
        type,
        formatIds.joinToString("\n"),
        title,
        image?.path,
        staging.path,
        merge,
        System.currentTimeMillis(),
        author = author,
        durationSeconds = durationSeconds,
        quality = quality,
    )

internal fun saveThumbnail(
    context: Context,
    id: String,
    thumbnail: Bitmap,
): File = File(context.noBackupFilesDir, "download-thumbnails/$id.jpg").also { writeThumbnail(it, thumbnail) }

private fun writeThumbnail(
    file: File,
    thumbnail: Bitmap,
) {
    try {
        file.parentFile?.mkdirs()
        val scale = minOf(1f, THUMBNAIL_EDGE.toFloat() / maxOf(thumbnail.width, thumbnail.height))
        val width = (thumbnail.width * scale).toInt().coerceAtLeast(1)
        val height = (thumbnail.height * scale).toInt().coerceAtLeast(1)
        val image = thumbnail.scale(width, height)
        try {
            file.outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, THUMBNAIL_QUALITY, it) }
        } finally {
            if (image !== thumbnail) image.recycle()
        }
    } catch (_: IOException) {
        // A missing thumbnail can use the standard media placeholder.
    }
}

private const val THUMBNAIL_EDGE = 256
private const val THUMBNAIL_QUALITY = 80

private fun preserveAttempt(job: DownloadJob) {
    val staging = File(job.stagingPath)
    val files = staging.listFiles().orEmpty().filter(File::isFile)
    if (files.isEmpty()) return
    val archive = File(staging, "previous-${UUID.randomUUID()}")
    if (!archive.mkdir()) throw IOException()
    for (file in files) {
        Files.move(file.toPath(), File(archive, file.name).toPath(), StandardCopyOption.ATOMIC_MOVE)
    }
}

private suspend fun pauseForAndroid(
    dao: DownloadDao,
    notifications: DownloadNotifications,
    error: DownloadError? = null,
) {
    if (dao.transitionQueue(RecoverableStates, JobState.AndroidPaused, schedulingError = error) > 0) {
        notifications.androidPaused(error == DownloadError.CouldNotStart)
    }
}
