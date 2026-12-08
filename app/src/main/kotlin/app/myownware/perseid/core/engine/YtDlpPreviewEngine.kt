package app.myownware.perseid.core.engine

import android.content.Context
import android.util.Log
import app.myownware.perseid.R
import app.myownware.perseid.core.locale.localizedContext
import com.fasterxml.jackson.databind.JsonNode
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.runInterruptible
import java.net.URI
import java.util.UUID

internal class YtDlpPreviewEngine(
    private val context: Context,
    private val cache: LinkMetadataCache,
) : PreviewEngine,
    PlaylistSource {
    override suspend fun prepare() {
        runInterruptible(Dispatchers.IO) { BundledEngine.prepare(context) }
    }

    override suspend fun thumbnail(url: String) = loadThumbnail(url)

    override suspend fun preview(url: String): MediaPreview {
        val metadata = linkMetadata(url).metadata
        if (metadata.isPlaylist()) throw PreviewFailure(PreviewError.Playlist)
        val author = metadata.metadataText("uploader") ?: metadata.metadataText("channel")
        return MediaPreview(
            title = previewTitle(metadata, url, author),
            author = author,
            durationSeconds = metadata.path("duration").asLong(-1).takeIf { it >= 0 },
            thumbnailUrl = metadata.metadataText("thumbnail"),
            options =
                if (metadata.metadataText("extractor_key") == "Generic" && URI.create(url).rawQuery != null) {
                    MediaOptions()
                } else {
                    metadata.mediaOptions()
                },
        )
    }

    /** Reads a link with the fastest working client; a second read within a few minutes reuses the first. */
    suspend fun linkMetadata(url: String): LinkMetadata {
        if (!isYoutubePreview(url)) return LinkMetadata(cache.read(url, null) { readMetadataFor(url) }, null)
        val (result, client) =
            youtubePreviewMetadata { client -> cache.read(url, client) { readMetadataFor(url, client) } }
        Log.d("PerseidPreview", "YouTube preview served by $client")
        return LinkMetadata(result, client)
    }

    private fun previewTitle(
        metadata: JsonNode,
        url: String,
        author: String?,
    ): String {
        val id = metadata.metadataText("id")
        val title = metadata.metadataText("title")?.trim()
        val description =
            metadata
                .metadataText("description")
                ?.lineSequence()
                ?.firstOrNull()
                ?.trim()
        val usable =
            sequenceOf(title, description).filterNotNull().firstOrNull { it.isNotBlank() && !it.isEngineFallback(id) }
        if (usable != null) return usable
        val site =
            metadata.metadataText("extractor_key")?.takeUnless { it == "Generic" }
                ?: URI.create(url).host.removePrefix("www.")
        val resources = localizedContext(context).resources
        return if (author == null || author == id) {
            resources.getString(R.string.preview_title_site, site)
        } else {
            resources.getString(R.string.preview_title_by, site, author)
        }
    }

    private suspend fun readMetadataFor(
        url: String,
        client: String? = null,
    ): JsonNode = runInterruptible(Dispatchers.IO) { readMetadata(extractMetadata(url, client)) }

    override fun list(url: String): Flow<PlaylistLine> =
        channelFlow {
            val request =
                metadataRequest(url).apply {
                    addOption("--lazy-playlist")
                    addOption("--playlist-items", "1:$MAX_PLAYLIST_ENTRIES")
                    addOption("--dump-json")
                }
            runInterruptible(Dispatchers.IO) {
                runEngine(url) {
                    BundledEngine.execute(request, UUID.randomUUID().toString()) { _, _, line ->
                        parsePlaylistLine(line)?.let { trySendBlocking(it) }
                    }
                }
            }
        }

    private fun extractMetadata(
        url: String,
        client: String?,
    ): String {
        val request =
            metadataRequest(url).apply {
                if (client != null) addOption("--extractor-args", "youtube:player_client=$client")
                // Only the first entry is needed to tell that a link is a playlist.
                addOption("--playlist-items", "1")
                addOption("--dump-single-json")
            }
        return runEngine(url) { BundledEngine.execute(request, UUID.randomUUID().toString()) }.out
    }

    private fun <T> runEngine(
        url: String,
        run: () -> T,
    ): T =
        try {
            run()
        } catch (failure: YoutubeDLException) {
            val error = classifyPreviewError(failure.message.orEmpty(), URI.create(url).host)
            throw PreviewFailure(error, failure)
        }

    private fun metadataRequest(url: String) =
        YoutubeDLRequest(url).apply {
            addOption("--ignore-config")
            addOption("--no-cache-dir")
            addOption("--no-plugin-dirs")
            addOption("--no-remote-components")
            addOption("--no-update")
            addOption("--no-playlist")
            addOption("--flat-playlist")
            addOption("--skip-download")
            addOption("--no-check-formats")
            addOption("--socket-timeout", SOCKET_TIMEOUT_SECONDS)
            addOption("--retries", 0)
            addOption("--extractor-retries", 0)
        }

    private companion object {
        const val SOCKET_TIMEOUT_SECONDS = 12
    }
}

private fun String.isEngineFallback(id: String?): Boolean {
    if (id == null) return false
    return this == id || endsWith(" video #$id", ignoreCase = true)
}
