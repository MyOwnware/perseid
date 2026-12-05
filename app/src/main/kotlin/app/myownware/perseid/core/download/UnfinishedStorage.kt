package app.myownware.perseid.core.download

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Paths

internal class UnfinishedStorage(
    private val context: Context,
    private val database: DownloadDatabase,
    private val scheduling: Mutex,
) {
    /** Saved audio and video, plus the partial files that [clear] removes. */
    suspend fun mediaBytes(): Long =
        withContext(Dispatchers.IO) {
            scheduling.withLock {
                database.withTransaction {
                    val storage = database.storage()
                    storage.savedBytes() + unfinishedBytes(storage.unfinished())
                }
            }
        }

    suspend fun removeOrphans() {
        val staging = File(context.noBackupFilesDir, "transfers")
        removeOrphanedPartials(staging, database.storage().jobIds().toSet())
    }

    suspend fun clear() =
        withContext(NonCancellable + Dispatchers.IO) {
            scheduling.withLock {
                database.withTransaction { clearUnfinished(database.storage().unfinished()) }
            }
        }
}

internal fun unfinishedBytes(jobs: List<DownloadJob>): Long =
    jobs.filter(DownloadJob::canClearPartial).sumOf { job ->
        val folder = Paths.get(job.stagingPath)
        if (!Files.exists(folder, LinkOption.NOFOLLOW_LINKS)) return@sumOf 0L
        Files.walk(folder).use { paths ->
            paths.filter { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }.mapToLong(Files::size).sum()
        }
    }

internal fun clearUnfinished(jobs: List<DownloadJob>) {
    for (job in jobs.filter(DownloadJob::canClearPartial)) {
        val folder = Paths.get(job.stagingPath)
        if (!Files.exists(folder, LinkOption.NOFOLLOW_LINKS)) continue
        deleteStaging(folder.toFile())
    }
}

private fun DownloadJob.canClearPartial(): Boolean = state == JobState.Failed || state == JobState.Cancelled

internal fun removeOrphanedPartials(
    staging: File,
    jobIds: Set<String>,
) {
    if (!Files.isDirectory(staging.toPath(), LinkOption.NOFOLLOW_LINKS)) return
    staging
        .listFiles()
        .orEmpty()
        .filter { it.name !in jobIds }
        .forEach(::deleteStaging)
}

private fun deleteStaging(folder: File) {
    Files.walk(folder.toPath()).use { paths ->
        paths.sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists)
    }
}
