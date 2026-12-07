package app.myownware.perseid.feature.download

import java.net.URI

private val sharedUrl = Regex("https?://[^\\s<>\"\\p{Cntrl}\\p{Z}]+", RegexOption.IGNORE_CASE)

internal fun firstSharedLink(text: String): String? =
    sharedUrl.findAll(text).firstNotNullOfOrNull { validatedLink(trimSharedPunctuation(it.value)) }

private fun trimSharedPunctuation(url: String): String {
    val candidate = url.trimEnd('.', ',', ';', '!', '\'', '…')
    val excess = candidate.count { it == ')' } - candidate.count { it == '(' }
    return candidate.dropLast(excess.coerceIn(0, candidate.takeLastWhile { it == ')' }.length))
}

internal fun validatedLink(text: String): String? {
    val url = text.trim()
    val uri =
        try {
            URI(url)
        } catch (_: java.net.URISyntaxException) {
            return null
        }
    return url.takeIf {
        uri.scheme?.lowercase() in setOf("http", "https") && uri.host != null && uri.userInfo == null
    }
}

internal fun siteName(url: String): String =
    URI(url)
        .host
        .lowercase()
        .removePrefix("www.")
        .removePrefix("m.")

// A watch link that also names a playlist is a single video: downloads always pass --no-playlist.
internal fun isPlaylistLink(url: String): Boolean {
    val uri = URI(url)
    val site = siteName(url)
    val path =
        uri.path
            .orEmpty()
            .lowercase()
            .trimEnd('/')
    val query = uri.query.orEmpty()
    return when {
        site.endsWith("youtube.com") -> isYoutubeCollection(path, query)
        site == "soundcloud.com" -> "/sets/" in "$path/"
        site == "vimeo.com" -> PlaylistSegments.any { path.startsWith(it) }
        site == "dailymotion.com" -> path.startsWith("/playlist/")
        site.endsWith("bandcamp.com") -> path.startsWith("/album/")
        else -> false
    }
}

private fun isYoutubeCollection(
    path: String,
    query: String,
): Boolean {
    if (path == "/playlist") return "list=" in query
    val first = path.split('/').getOrNull(1).orEmpty()
    val channel = first.startsWith("@") || first in setOf("channel", "c", "user")
    return channel && "/shorts/" !in path && !path.endsWith("/live")
}

private val PlaylistSegments = listOf("/showcase/", "/album/", "/channels/")
