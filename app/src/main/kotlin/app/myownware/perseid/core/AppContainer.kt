package app.myownware.perseid.core

import android.content.Context
import android.os.SystemClock
import androidx.room.Room
import app.myownware.perseid.BuildConfig
import app.myownware.perseid.core.download.DownloadCoordinator
import app.myownware.perseid.core.download.DownloadDatabase
import app.myownware.perseid.core.download.LinkResolver
import app.myownware.perseid.core.download.YtDlpTransferEngine
import app.myownware.perseid.core.download.freeBytes
import app.myownware.perseid.core.engine.EngineUpdater
import app.myownware.perseid.core.engine.LinkMetadataCache
import app.myownware.perseid.core.engine.PreviewEngine
import app.myownware.perseid.core.engine.YtDlpPreviewEngine
import app.myownware.perseid.core.locale.LANGUAGE_PREFERENCES
import app.myownware.perseid.core.player.PlaybackHistory
import app.myownware.perseid.core.preferences.AppPreferences
import app.myownware.perseid.core.update.AppUpdates
import app.myownware.perseid.feature.download.PlaylistInputs
import app.myownware.perseid.feature.download.PreviewLinkResolver
import app.myownware.perseid.feature.library.LibraryFiles
import app.myownware.perseid.feature.library.LibraryFolders

class AppContainer(
    context: Context,
) {
    private val database by lazy {
        Room.databaseBuilder(context.applicationContext, DownloadDatabase::class.java, "perseid.db").build()
    }
    internal val preferences by lazy {
        AppPreferences(context.getSharedPreferences(LANGUAGE_PREFERENCES, Context.MODE_PRIVATE))
    }
    internal val library by lazy { LibraryFiles(database.library(), context.contentResolver) }
    internal val folders by lazy { LibraryFolders(database.library(), database.order()) }
    internal val playbackHistory by lazy { PlaybackHistory(database.playback()) }
    internal val downloadDao get() = database.downloads()
    internal val sharedLinkDao get() = database.sharedLinks()
    internal val playlistDao get() = database.playlists()
    internal val errorDetailDao get() = database.errorDetails()
    internal val downloads by lazy { DownloadCoordinator(context.applicationContext, database) }
    private val linkMetadata = LinkMetadataCache(SystemClock::elapsedRealtime)
    internal val engineUpdater by lazy {
        EngineUpdater(context.applicationContext, downloads.execution, linkMetadata::clear)
    }
    internal val transferEngine by lazy { YtDlpTransferEngine(context.applicationContext, ytDlpPreview::linkMetadata) }
    private val ytDlpPreview = YtDlpPreviewEngine(context.applicationContext, linkMetadata)
    internal val previewEngine: PreviewEngine = ytDlpPreview
    internal val playlists by lazy {
        PlaylistInputs(ytDlpPreview, { database.storage().savedLinks() }, { freeBytes(context.applicationContext) })
    }
    internal val linkResolver: LinkResolver by lazy { PreviewLinkResolver(previewEngine) }
    internal val updates by lazy {
        AppUpdates(context.getSharedPreferences("updates", Context.MODE_PRIVATE), BuildConfig.VERSION_NAME)
    }
}
