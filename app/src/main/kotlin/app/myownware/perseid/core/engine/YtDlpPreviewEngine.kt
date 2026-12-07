package app.myownware.perseid.core.engine

import android.content.Context
import android.util.Log
import app.myownware.perseid.R
import app.myownware.perseid.core.locale.localizedContext
import com.fasterxml.jackson.databind.JsonNode
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import java.net.URI
import java.util.UUID

internal class YtDlpPreviewEngine(
    private val context: Context,
) : PreviewEngine {
    override suspend fun prepare() {
        runInterruptible(Dispatchers.IO) { BundledEngine.prepare(context) }
    }

    override suspend fun thumbnail(url: String) = loadThumbnail(url)

    override suspend fun preview(url: String): MediaPreview {
        val metadata =
            if (isYoutubePreview(url)) {
                val (result, client) = youtubePreviewMetadata { readMetadataFor(url, it) }
                Log.d("PerseidPreview", "YouTube preview served by $client")
                result
            } else {
                readMetadataFor(url)
            }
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

    private fun extractMetadata(
        url: String,
        client: String?,
    ): String {
        val request =
            YoutubeDLRequest(url).apply {
                addOption("--ignore-config")
                if (client != null) addOption("--extractor-args", "youtube:player_client=$client")
                addOption("--no-cache-dir")
                addOption("--no-plugin-dirs")
                addOption("--no-remote-components")
                addOption("--no-update")
                addOption("--no-playlist")
                // A playlist is refused anyway, so its entries are listed without being read one by one.
                addOption("--flat-playlist")
                addOption("--skip-download")
                addOption("--no-check-formats")
                addOption("--dump-single-json")
                addOption("--socket-timeout", SOCKET_TIMEOUT_SECONDS)
                addOption("--retries", 0)
                addOption("--extractor-retries", 0)
            }
        val response =
            try {
                BundledEngine.execute(request, UUID.randomUUID().toString())
            } catch (failure: YoutubeDLException) {
                val error = classifyPreviewError(failure.message.orEmpty(), URI.create(url).host)
                throw PreviewFailure(error, failure)
            }
        return response.out
    }

    private companion object {
        const val SOCKET_TIMEOUT_SECONDS = 12
    }
}

private fun String.isEngineFallback(id: String?): Boolean {
    if (id == null) return false
    return this == id || endsWith(" video #$id", ignoreCase = true)
}
