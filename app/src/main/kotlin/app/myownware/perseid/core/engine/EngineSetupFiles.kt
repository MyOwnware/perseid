package app.myownware.perseid.core.engine

import android.content.Context
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption

internal fun cleanEngineSetup(context: Context) {
    val backup = context.noBackupFilesDir
    val python = File(backup, "youtubedl-android/packages/python/usr")
    File(python, "lib/quickjs/libquickjs.a").delete()
    File(python, ".cache/yt-dlp").deleteRecursively()
    File(backup, "yt-dlp-cache").deleteRecursively()
}

internal fun prepareEngineScratch(cache: File): File {
    cache.listFiles()?.filter { legacyScratchName.matches(it.name) }?.forEach(::clearEngineScratch)
    val scratch = File(cache, "yt-dlp-scratch")
    clearEngineScratch(scratch)
    if (!scratch.mkdirs()) throw IOException("Could not create engine scratch directory")
    return scratch
}

internal fun clearEngineScratch(file: File) {
    val path = file.toPath()
    if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) return
    Files.walk(path).use { paths ->
        paths.sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists)
    }
}

private val legacyScratchName =
    Regex("tmp[a-z0-9_]{8}(?:\\.(?:js|cookies|tmp(?:\\.(?:part|ytdl)(?:-Frag[0-9]+)?)?))?|yt_dlp[a-z0-9_]{8}")
