package app.myownware.perseid.core.engine

import com.fasterxml.jackson.databind.JsonNode
import java.net.URI

internal data class LinkMetadata(
    val metadata: JsonNode,
    val client: String?,
)

/** Keeps what the engine read about a link in memory, so a preview and the download after it read the link once. */
internal class LinkMetadataCache(
    private val now: () -> Long,
) {
    private class Entry(
        val metadata: JsonNode,
        val savedAt: Long,
    )

    private val entries = LinkedHashMap<String, Entry>()

    @Synchronized
    fun get(
        url: String,
        client: String?,
    ): JsonNode? {
        val key = key(url, client)
        val entry = entries[key]?.takeIf { now() - it.savedAt <= LIFETIME_MILLIS }
        if (entry == null) entries.remove(key)
        return entry?.metadata
    }

    @Synchronized
    fun put(
        url: String,
        client: String?,
        metadata: JsonNode,
    ) {
        val key = key(url, client)
        entries.remove(key)
        entries[key] = Entry(metadata, now())
        while (entries.size > MAX_LINKS) entries.remove(entries.keys.first())
    }

    @Synchronized
    fun clear() = entries.clear()

    suspend fun read(
        url: String,
        client: String?,
        extract: suspend () -> JsonNode,
    ): JsonNode = get(url, client) ?: extract().also { put(url, client, it) }

    private fun key(
        url: String,
        client: String?,
    ) = "${client.orEmpty()}|${normalizedLink(url)}"
}

internal fun normalizedLink(url: String): String {
    val uri = URI(url.trim()).normalize()
    val authority = uri.rawAuthority ?: return uri.toString().substringBefore('#')
    val query = uri.rawQuery?.let { "?$it" }.orEmpty()
    return "${uri.scheme.lowercase()}://${authority.lowercase()}${uri.rawPath.orEmpty()}$query"
}

// Format addresses stay valid for hours; a short lifetime keeps old reads from piling up in memory.
private const val LIFETIME_MILLIS = 10 * 60 * 1000L
private const val MAX_LINKS = 4
