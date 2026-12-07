package app.myownware.perseid.feature.download

import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.PlaylistEntry
import app.myownware.perseid.core.engine.PlaylistHeader
import app.myownware.perseid.core.engine.PlaylistLine
import app.myownware.perseid.core.preferences.VideoQuality

internal data class PlaylistPreview(
    val url: String,
    val type: MediaType,
    val quality: VideoQuality,
    val header: PlaylistHeader = PlaylistHeader(null, null, null),
    val entries: List<PlaylistEntry> = emptyList(),
    val selected: Set<String> = emptySet(),
    val saved: Set<String> = emptySet(),
    val loading: Boolean = true,
    // After "Select none", entries that are still arriving stay unchecked too.
    val selectArrivals: Boolean = true,
    val notice: PlaylistNotice? = null,
    val queued: Int? = null,
) : PreviewState {
    private val known = entries.mapTo(HashSet()) { it.url }

    val selectedEntries get() = entries.filter { it.url in selected }

    /** Every entry "Select all" checks: available and not already in the Library. */
    private val usual get() = entries.filter { it.unavailable == null && it.url !in saved }

    val allSelected get() = usual.isNotEmpty() && usual.all { it.url in selected }

    val totalSeconds: Long?
        get() =
            if (entries.isNotEmpty() && entries.all { it.durationSeconds != null }) {
                entries.sumOf { checkNotNull(it.durationSeconds) }
            } else {
                null
            }

    fun withLine(
        line: PlaylistLine,
        isSaved: (String) -> Boolean,
    ): PlaylistPreview {
        val entry = line.entry
        if (entry.url in known) return this
        val saved = isSaved(entry.url)
        val checked = selectArrivals && entry.unavailable == null && !saved
        return copy(
            header = header.filledFrom(line.header),
            entries = entries + entry,
            selected = if (checked) selected + entry.url else selected,
            saved = if (saved) this.saved + entry.url else this.saved,
        )
    }

    fun toggle(url: String): PlaylistPreview {
        val entry = entries.firstOrNull { it.url == url }
        return when {
            entry == null || entry.unavailable != null -> this
            url in selected -> copy(selected = selected - url)
            else -> copy(selected = selected + url)
        }
    }

    fun selectAll() = copy(selected = selected + usual.map { it.url }, selectArrivals = true)

    fun selectNone() = copy(selected = emptySet(), selectArrivals = false)
}

private fun PlaylistHeader.filledFrom(line: PlaylistHeader): PlaylistHeader {
    val count = count ?: line.count
    return PlaylistHeader(title ?: line.title, owner ?: line.owner, count)
}

internal const val PLAYLIST_CONFIRMATION_THRESHOLD = 50

internal fun needsConfirmation(count: Int): Boolean = count > PLAYLIST_CONFIRMATION_THRESHOLD
