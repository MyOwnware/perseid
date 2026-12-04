package app.myownware.perseid.feature.player

import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.feature.library.libraryMedia
import java.io.File

internal fun List<QueuedMedia>.playable() = filter { it.job.state == JobState.Saved && it.job.contentUri != null }

internal fun Player.playQueue(
    queue: List<QueuedMedia>,
    startId: String,
) {
    val items = queue.mapNotNull { it.toMediaItem() }
    if (items.isEmpty()) return
    setMediaItems(items, items.indexOfFirst { it.mediaId == startId }.coerceAtLeast(0), 0)
    prepare()
    play()
}

internal fun seekFraction(
    positionMs: Long,
    durationMs: Long,
): Float = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

internal val MediaItem.title: String
    get() = mediaMetadata.title?.toString().orEmpty()

internal val MediaItem.isVideo: Boolean
    get() = mediaMetadata.mediaType == MediaMetadata.MEDIA_TYPE_VIDEO

private fun QueuedMedia.toMediaItem(): MediaItem? {
    val media = job.libraryMedia() ?: return null
    val type = if (job.type == MediaType.Video) MediaMetadata.MEDIA_TYPE_VIDEO else MediaMetadata.MEDIA_TYPE_MUSIC
    val metadata =
        MediaMetadata
            .Builder()
            .setTitle(title)
            .setArtist(job.author)
            .setArtworkUri(job.thumbnailPath?.let { File(it).toUri() })
            .setMediaType(type)
            .build()
    return MediaItem
        .Builder()
        .setMediaId(job.id)
        .setUri(media.uri)
        .setMimeType(media.mime)
        .setMediaMetadata(metadata)
        .build()
}
