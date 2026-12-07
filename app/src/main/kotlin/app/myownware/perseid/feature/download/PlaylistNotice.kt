package app.myownware.perseid.feature.download

import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.PlaylistEntry
import app.myownware.perseid.core.preferences.VideoQuality

internal sealed interface PlaylistNotice {
    data class Confirm(
        val count: Int,
    ) : PlaylistNotice

    /** The estimate is above the free space; the user may still go on. */
    data class LowSpace(
        val needed: Long,
        val free: Long,
    ) : PlaylistNotice
}

/** What must be shown before [count] videos are queued, or null when they can be queued at once. */
internal fun playlistNotice(
    count: Int,
    neededBytes: Long?,
    freeBytes: Long,
): PlaylistNotice? =
    when {
        neededBytes != null && neededBytes > freeBytes -> PlaylistNotice.LowSpace(neededBytes, freeBytes)
        needsConfirmation(count) -> PlaylistNotice.Confirm(count)
        else -> null
    }

/** Sizes are unknown until each video is read, so the estimate uses durations and a typical bitrate. */
internal fun estimatedBytes(
    entries: List<PlaylistEntry>,
    type: MediaType,
    quality: VideoQuality,
): Long? {
    val known = entries.mapNotNull { it.durationSeconds }
    if (known.isEmpty()) return null
    val seconds = known.sum() + (entries.size - known.size) * known.average().toLong()
    return seconds * bytesPerSecond(type, quality)
}

// Typical H.264 and AAC bitrates; a 1080p NASA video measured 520 kB/s.
private fun bytesPerSecond(
    type: MediaType,
    quality: VideoQuality,
): Long =
    when {
        type == MediaType.Audio -> AUDIO_BYTES_PER_SECOND
        quality == VideoQuality.UpTo480 -> SD_BYTES_PER_SECOND
        quality == VideoQuality.UpTo720 -> HD_BYTES_PER_SECOND
        quality == VideoQuality.UpTo1080 -> FULL_HD_BYTES_PER_SECOND
        else -> BEST_BYTES_PER_SECOND
    }

private const val AUDIO_BYTES_PER_SECOND = 16_000L
private const val SD_BYTES_PER_SECOND = 125_000L
private const val HD_BYTES_PER_SECOND = 250_000L
private const val FULL_HD_BYTES_PER_SECOND = 500_000L
private const val BEST_BYTES_PER_SECOND = 1_000_000L
