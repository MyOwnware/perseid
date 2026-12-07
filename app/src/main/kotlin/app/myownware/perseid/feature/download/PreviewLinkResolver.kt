package app.myownware.perseid.feature.download

import app.myownware.perseid.core.download.DownloadError
import app.myownware.perseid.core.download.DownloadFailure
import app.myownware.perseid.core.download.LinkResolver
import app.myownware.perseid.core.download.ResolvedLink
import app.myownware.perseid.core.engine.MediaPreview
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.PreviewEngine
import app.myownware.perseid.core.engine.PreviewError
import app.myownware.perseid.core.engine.PreviewFailure
import app.myownware.perseid.core.preferences.Preferences
import app.myownware.perseid.core.preferences.VideoQuality

internal class PreviewLinkResolver(
    private val engine: PreviewEngine,
) : LinkResolver {
    override suspend fun resolve(
        url: String,
        type: MediaType,
        quality: VideoQuality,
    ): ResolvedLink {
        val media =
            try {
                engine.prepare()
                engine.preview(url)
            } catch (failure: PreviewFailure) {
                throw DownloadFailure(failure.error.downloadError(), failure)
            }
        val request = defaultRequest(media, url, Preferences(choice = type, quality = quality))
        return ResolvedLink(request, media.thumbnailUrl?.let { engine.thumbnail(it) })
    }
}

internal fun defaultRequest(
    media: MediaPreview,
    url: String,
    defaults: Preferences,
) = DownloadUiState(preview = initialPreview(media, url, defaults)).downloadRequest()
    ?: throw DownloadFailure(DownloadError.Refused)

private fun PreviewError.downloadError(): DownloadError =
    when (this) {
        PreviewError.Offline -> DownloadError.Offline
        PreviewError.Unsupported -> DownloadError.Unsupported
        PreviewError.SignIn, PreviewError.InstagramSignIn -> DownloadError.SignIn
        PreviewError.NotFound -> DownloadError.NotFound
        PreviewError.SiteChanged -> DownloadError.SiteChanged
        PreviewError.Playlist -> DownloadError.Playlist
        PreviewError.Unknown -> DownloadError.Unknown
    }
