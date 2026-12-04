package app.myownware.perseid.feature.player

import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.player.DURATION_MS_KEY
import app.myownware.perseid.core.player.RESUME_MS_KEY
import app.myownware.perseid.feature.library.libraryMedia
import java.io.File

internal fun List<QueuedMedia>.playable() = filter { it.job.state == JobState.Saved && it.job.contentUri != null }

internal fun Player.playQueue(
    queue: List<QueuedMedia>,
    startId: String,
) {
    val items = queue.mapNotNull { it.toMediaItem() }
    if (items.isEmpty()) return
    // The playback service seeks to the saved spot when the item starts.
    setMediaItems(items, items.indexOfFirst { it.mediaId == startId }.coerceAtLeast(0), 0)
    prepare()
    play()
}

/** The file a folder continues from: the one left halfway, or the one after the last finished. */
internal fun List<DownloadJob>.resumeTarget(): DownloadJob? {
    val last = filter { it.playedAt != null }.maxByOrNull { it.playedAt ?: 0 } ?: return firstOrNull()
    return if (last.playbackMs != null) last else getOrNull(indexOf(last) + 1) ?: first()
}

internal fun seekFraction(
    positionMs: Long,
    durationMs: Long,
): Float = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

internal fun DownloadJob.playedFraction(): Float? {
    val position = playbackMs?.takeIf { it > 0 }
    val duration = durationSeconds?.times(MILLIS_PER_SECOND)?.takeIf { it > 0 }
    return if (position == null || duration == null) null else seekFraction(position, duration)
}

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
            .setExtras(job.playbackExtras())
            .build()
    return MediaItem
        .Builder()
        .setMediaId(job.id)
        .setUri(media.uri)
        .setMimeType(media.mime)
        .setMediaMetadata(metadata)
        .build()
}

private fun DownloadJob.playbackExtras() =
    Bundle().apply {
        putLong(RESUME_MS_KEY, playbackMs ?: 0)
        putLong(DURATION_MS_KEY, durationSeconds?.times(MILLIS_PER_SECOND) ?: C.TIME_UNSET)
    }

private const val MILLIS_PER_SECOND = 1000
