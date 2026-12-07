package app.myownware.perseid.core.engine

import com.fasterxml.jackson.core.JacksonException
import com.fasterxml.jackson.databind.JsonNode
import kotlinx.coroutines.flow.Flow

internal fun interface PlaylistSource {
    fun list(url: String): Flow<PlaylistLine>
}

internal data class PlaylistHeader(
    val title: String?,
    val owner: String?,
    val count: Int?,
)

internal enum class Unavailable { Private, Deleted, MembersOnly, NotYet }

internal data class PlaylistEntry(
    val url: String,
    val title: String?,
    val durationSeconds: Long? = null,
    val thumbnailUrl: String? = null,
    val unavailable: Unavailable? = null,
)

internal data class PlaylistLine(
    val header: PlaylistHeader,
    val entry: PlaylistEntry,
)

internal const val MAX_PLAYLIST_ENTRIES = 1000

/** Reads one line of `--flat-playlist --dump-json` output; other lines give null. */
internal fun parsePlaylistLine(line: String): PlaylistLine? =
    readJsonLine(line)?.takeUnless { it.isPlaylist() || it.metadataText("ie_key") == "YoutubeTab" }?.toPlaylistLine()

private fun JsonNode.toPlaylistLine(): PlaylistLine? {
    val url = metadataText("url") ?: metadataText("webpage_url") ?: return null
    val header =
        PlaylistHeader(
            metadataText("playlist_title") ?: metadataText("playlist"),
            metadataText("playlist_uploader") ?: metadataText("playlist_channel"),
            path("playlist_count").takeIf { it.isIntegralNumber }?.asInt(),
        )
    val entry =
        PlaylistEntry(
            url = url,
            title = metadataText("title")?.trim(),
            durationSeconds = positiveDuration(),
            thumbnailUrl = rowThumbnail(),
            unavailable = unavailable(),
        )
    return PlaylistLine(header, entry)
}

private fun JsonNode.positiveDuration(): Long? = path("duration").takeIf { it.isNumber }?.asLong()?.takeIf { it > 0 }

private fun readJsonLine(line: String): JsonNode? =
    try {
        if (line.startsWith("{")) readMetadata(line) else null
    } catch (_: JacksonException) {
        null
    }

private fun JsonNode.unavailable(): Unavailable? {
    val availability = metadataText("availability")
    return when {
        availability == "private" || metadataText("title") == "[Private video]" -> Unavailable.Private
        metadataText("title") == "[Deleted video]" -> Unavailable.Deleted
        availability == "subscriber_only" || availability == "premium_only" -> Unavailable.MembersOnly
        metadataText("live_status") == "is_upcoming" -> Unavailable.NotYet
        else -> null
    }
}

private fun JsonNode.rowThumbnail(): String? {
    val sized =
        path("thumbnails").mapNotNull { image ->
            image.metadataText("url")?.let { it to image.path("width").asInt() }
        }
    return sized.firstOrNull { it.second >= ROW_THUMBNAIL_WIDTH }?.first
        ?: sized.lastOrNull()?.first
        ?: metadataText("thumbnail")
}

private const val ROW_THUMBNAIL_WIDTH = 240
