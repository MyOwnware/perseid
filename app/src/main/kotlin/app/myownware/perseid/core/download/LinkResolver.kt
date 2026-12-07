package app.myownware.perseid.core.download

import android.graphics.Bitmap
import app.myownware.perseid.core.engine.DownloadRequest
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.preferences.VideoQuality

internal data class ResolvedLink(
    val request: DownloadRequest,
    val thumbnail: Bitmap?,
)

internal fun interface LinkResolver {
    suspend fun resolve(
        url: String,
        type: MediaType,
        quality: VideoQuality,
    ): ResolvedLink
}
