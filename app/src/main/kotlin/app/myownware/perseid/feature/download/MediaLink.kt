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
    if (path == "/playlist") return youtubeList(query)?.let { !isYoutubeMix(it) } == true
    val first = path.split('/').getOrNull(1).orEmpty()
    val channel = first.startsWith("@") || first in setOf("channel", "c", "user")
    return channel && "/shorts/" !in path && !path.endsWith("/live")
}

private val PlaylistSegments = listOf("/showcase/", "/album/", "/channels/")

// A Mix never ends and YouTube refuses to list it, so it opens as the video it started from.
internal fun singleVideoForMix(url: String): String {
    val uri = URI(url)
    val list = youtubeList(uri.rawQuery.orEmpty())
    val playlistPage = siteName(url).endsWith("youtube.com") && uri.path?.trimEnd('/') == "/playlist"
    if (!playlistPage || list == null || !isYoutubeMix(list)) return url
    return "https://www.youtube.com/watch?v=${list.takeLast(YOUTUBE_VIDEO_ID_LENGTH)}"
}

// A channel home lists its Videos, Live and Shorts tabs one after the other; the Videos tab is what people expect.
internal fun playlistListingLink(url: String): String {
    val uri = URI(url)
    val segments =
        uri.path
            .orEmpty()
            .trim('/')
            .split('/')
    val home =
        when (segments.size) {
            1 -> segments[0].startsWith("@")
            2 -> segments[0] in setOf("channel", "c", "user")
            else -> false
        }
    if (!siteName(url).endsWith("youtube.com") || !home) return url
    val query = uri.rawQuery?.let { "?$it" }.orEmpty()
    return "${uri.scheme}://${uri.rawAuthority}/${segments.joinToString("/")}/videos$query"
}

private fun youtubeList(query: String): String? =
    query
        .split('&')
        .firstOrNull { it.startsWith("list=") }
        ?.removePrefix("list=")
        ?.takeIf { it.isNotEmpty() }

private fun isYoutubeMix(list: String): Boolean =
    list.startsWith("RD") && !list.startsWith("RDCLAK") && list.length >= YOUTUBE_VIDEO_ID_LENGTH + 2

private const val YOUTUBE_VIDEO_ID_LENGTH = 11
