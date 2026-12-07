package app.myownware.perseid.feature.download

import java.net.URI
import java.net.URISyntaxException

/** Names the same video for any link form, so a playlist entry matches a file saved from another link. */
internal fun mediaKey(url: String): String {
    val uri =
        try {
            URI(url).takeIf { it.host != null }
        } catch (_: URISyntaxException) {
            null
        }
    val site = uri?.let { siteName(url).removePrefix("music.") }
    val path = uri?.path.orEmpty().trimEnd('/')
    val youtubeId =
        when {
            site == "youtu.be" -> path.removePrefix("/")
            site?.endsWith("youtube.com") == true -> youtubeVideoId(path, uri.rawQuery.orEmpty())
            else -> null
        }
    return when {
        site == null -> url
        !youtubeId.isNullOrEmpty() -> "youtube:$youtubeId"
        else -> site + path + uri.rawQuery?.let { "?$it" }.orEmpty()
    }
}

private fun youtubeVideoId(
    path: String,
    query: String,
): String? {
    val segments = path.split('/')
    if (segments.getOrNull(1) in setOf("shorts", "live", "embed")) return segments.getOrNull(2)
    return query
        .split('&')
        .firstOrNull { it.startsWith("v=") }
        ?.removePrefix("v=")
}
