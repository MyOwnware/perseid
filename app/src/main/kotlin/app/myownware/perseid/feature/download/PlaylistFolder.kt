package app.myownware.perseid.feature.download

import app.myownware.perseid.feature.library.FOLDER_NAME_MAX_LENGTH

private val UnsafeFolderCharacters = Regex("""[\p{Cc}<>:"/\\|?*]+""")
private val Spaces = Regex("""\s+""")
private const val FALLBACK_FOLDER = "Playlist"

/** A name that works both as a folder in Download/Perseid and as a Library folder. */
internal fun playlistFolderName(title: String?): String {
    val cleaned =
        title
            .orEmpty()
            .replace(UnsafeFolderCharacters, " ")
            .replace(Spaces, " ")
            .trim(' ', '.')
    val points = cleaned.codePoints().limit(FOLDER_NAME_MAX_LENGTH.toLong()).toArray()
    return String(points, 0, points.size).trimEnd(' ', '.').ifEmpty { FALLBACK_FOLDER }
}
