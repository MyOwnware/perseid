package app.myownware.perseid.core.download

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Process
import app.myownware.perseid.core.engine.EngineStore
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

internal data class StorageUsage(
    val app: Long,
    val engine: Long,
    val previousEngine: Long,
    val partials: Long,
    val cache: Long,
    val database: Long,
    val other: Long,
    val clearable: Long,
) {
    val total get() = app + engine + previousEngine + partials + cache + database + other
}

internal fun measureStorage(
    context: Context,
    clearable: Long,
): StorageUsage {
    val stats =
        context
            .getSystemService(StorageStatsManager::class.java)
            .queryStatsForPackage(context.applicationInfo.storageUuid, context.packageName, Process.myUserHandle())
    val backup = context.noBackupFilesDir
    val wrapper = File(backup, "youtubedl-android")
    val engineFiles = File(backup, "download-engine")
    val selection = EngineStore(engineFiles, File(wrapper, "yt-dlp/yt-dlp")).selection()
    val previous = selection?.previous?.let { File(engineFiles, "release-$it").fileBytes() } ?: 0
    val engine = wrapper.fileBytes() + engineFiles.fileBytes() - previous
    val partials = File(backup, "transfers").fileBytes()
    val cache = context.cacheDir.fileBytes() + context.codeCacheDir.fileBytes()
    val workDatabase = backup.listFiles().orEmpty().filter { it.name.startsWith("androidx.work.workdb") }
    val database = File(context.dataDir, "databases").fileBytes() + workDatabase.sumOf { it.fileBytes() }
    val other = (stats.dataBytes - engine - previous - partials - cache - database).coerceAtLeast(0)
    return StorageUsage(stats.appBytes, engine, previous, partials, cache, database, other, clearable)
}

private fun File.fileBytes(): Long {
    if (!Files.exists(toPath(), LinkOption.NOFOLLOW_LINKS)) return 0
    return Files.walk(toPath()).use { paths ->
        paths.filter { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) }.mapToLong(Files::size).sum()
    }
}
