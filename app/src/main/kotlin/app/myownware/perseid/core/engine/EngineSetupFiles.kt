package app.myownware.perseid.core.engine

import android.content.Context
import java.io.File

internal fun cleanEngineSetup(context: Context) {
    val backup = context.noBackupFilesDir
    val python = File(backup, "youtubedl-android/packages/python/usr")
    File(python, "lib/quickjs/libquickjs.a").delete()
    File(python, ".cache/yt-dlp").deleteRecursively()
    File(backup, "yt-dlp-cache").deleteRecursively()
}
