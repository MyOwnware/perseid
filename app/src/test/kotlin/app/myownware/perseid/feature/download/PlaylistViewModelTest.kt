package app.myownware.perseid.feature.download

import app.myownware.perseid.core.engine.MediaPreview
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.PlaylistEntry
import app.myownware.perseid.core.engine.PlaylistHeader
import app.myownware.perseid.core.engine.PlaylistLine
import app.myownware.perseid.core.engine.PlaylistSource
import app.myownware.perseid.core.engine.PreviewEngine
import app.myownware.perseid.core.engine.PreviewError
import app.myownware.perseid.core.engine.PreviewFailure
import app.myownware.perseid.core.preferences.Preferences
import app.myownware.perseid.core.preferences.VideoQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistViewModelTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val engine = SingleVideoEngine()
    private val source = FakePlaylists()
    private val defaults = Preferences(choice = MediaType.Audio, quality = VideoQuality.UpTo720)
    private val savedLinks = listOf("https://youtu.be/b")
    private var freeBytes = Long.MAX_VALUE
    private val model =
        DownloadViewModel(
            engine,
            scope,
            preferences = { defaults },
            playlists = PlaylistInputs(source, { savedLinks }, { freeBytes }),
        )

    @After
    fun close() {
        scope.cancel()
    }

    @Test
    fun aPlaylistLinkListsEntriesWithoutReadingASingleVideo() {
        model.paste("https://www.youtube.com/@NASA")
        assertEquals(listOf("https://www.youtube.com/@NASA/videos"), source.requested)
        assertEquals(PreviewState.Loading, model.state.value.preview)

        source.lines.trySend(line("a"))
        source.lines.trySend(line("b"))
        val listing = model.state.value.preview as PlaylistPreview
        assertEquals(listOf("a", "b"), listing.entries.map { it.url })
        assertEquals(MediaType.Audio, listing.type)
        assertEquals(VideoQuality.UpTo720, listing.quality)
        assertTrue(listing.loading)

        source.lines.close()
        assertFalse((model.state.value.preview as PlaylistPreview).loading)
        assertEquals(0, engine.previews)
    }

    @Test
    fun videosAlreadyInTheLibraryArriveMarkedAndUnchecked() {
        model.paste("https://www.youtube.com/playlist?list=PL1")
        source.lines.trySend(line("https://www.youtube.com/watch?v=a"))
        source.lines.trySend(line("https://www.youtube.com/watch?v=b"))

        val listing = model.state.value.preview as PlaylistPreview
        assertEquals(setOf("https://www.youtube.com/watch?v=b"), listing.saved)
        assertEquals(setOf("https://www.youtube.com/watch?v=a"), listing.selected)
    }

    @Test
    fun aLinkTheEngineReportsAsAPlaylistIsListedToo() {
        engine.failure = PreviewFailure(PreviewError.Playlist)
        model.paste("https://www.zdf.de/serien/die-bergretter-104?staffel=2")
        assertEquals(listOf("https://www.zdf.de/serien/die-bergretter-104?staffel=2"), source.requested)
    }

    @Test
    fun entriesListedBeforeAFailureStayUsable() {
        model.paste("https://www.youtube.com/playlist?list=PL1")
        source.lines.trySend(line("a"))
        source.lines.close(PreviewFailure(PreviewError.Offline))

        val listing = model.state.value.preview as PlaylistPreview
        assertEquals(1, listing.entries.size)
        assertFalse(listing.loading)
    }

    @Test
    fun aPlaylistThatFailsOrListsNothingShowsAnError() {
        model.paste("https://www.youtube.com/playlist?list=PL1")
        source.lines.close(PreviewFailure(PreviewError.Offline))
        assertEquals(PreviewError.Offline, (model.state.value.preview as PreviewState.Failed).error)

        source.lines = Channel(Channel.UNLIMITED)
        model.paste("https://www.youtube.com/playlist?list=PL2")
        source.lines.close()
        assertEquals(PreviewError.NotFound, (model.state.value.preview as PreviewState.Failed).error)
    }

    @Test
    fun choicesApplyToTheWholePlaylist() {
        model.paste("https://www.youtube.com/playlist?list=PL1")
        source.lines.trySend(line("a"))
        source.lines.trySend(line("b"))

        model.selectType(MediaType.Video)
        model.playlist.edit { it.copy(quality = VideoQuality.Best) }
        model.playlist.edit { it.toggle("a") }

        val listing = model.state.value.preview as PlaylistPreview
        assertEquals(MediaType.Video, listing.type)
        assertEquals(VideoQuality.Best, listing.quality)
        assertEquals(setOf("b"), listing.selected)
        model.playlist.edit { it.selectNone() }
        assertEquals(emptySet<String>(), (model.state.value.preview as PlaylistPreview).selected)
        model.playlist.edit { it.selectAll() }
        assertEquals(setOf("a", "b"), (model.state.value.preview as PlaylistPreview).selected)
    }

    @Test
    fun moreThanFiftyVideosWaitForConfirmation() {
        model.paste("https://www.youtube.com/playlist?list=PL1")
        repeat(51) { source.lines.trySend(line("v$it")) }

        model.playlist.download()
        assertEquals(PlaylistNotice.Confirm(51), awaitListing { it.notice != null }.notice)
        assertEquals(null, listing().queued)

        model.playlist.confirm()
        assertEquals(null, listing().notice)
        assertEquals(51, awaitListing { it.queued != null }.queued)
    }

    @Test
    fun fiftyVideosQueueAtOnceAndADismissedConfirmationQueuesNothing() {
        model.paste("https://www.youtube.com/playlist?list=PL1")
        repeat(51) { source.lines.trySend(line("v$it")) }
        model.playlist.edit { it.toggle("v0") }

        model.playlist.download()
        assertEquals(50, awaitListing { it.queued != null }.queued)

        model.playlist.queuedShown()
        model.playlist.edit { it.toggle("v0") }
        model.playlist.download()
        awaitListing { it.notice != null }
        model.playlist.dismissNotice()
        assertEquals(null, listing().notice)
        assertEquals(null, listing().queued)
    }

    @Test
    fun aSelectionThatMayNotFitWarnsAndCanStillBeDownloaded() {
        freeBytes = 1_000
        model.paste("https://www.youtube.com/playlist?list=PL1")
        source.lines.trySend(PlaylistLine(PlaylistHeader("List", null, null), PlaylistEntry("a", "A", 600)))

        model.playlist.download()
        assertEquals(PlaylistNotice.LowSpace(600 * 16_000L, 1_000), awaitListing { it.notice != null }.notice)
        assertEquals(null, listing().queued)

        model.playlist.confirm()
        assertEquals(1, awaitListing { it.queued != null }.queued)
    }

    @Test
    fun selectFewerClosesTheWarningAndAChangedSelectionClearsIt() {
        freeBytes = 1_000
        model.paste("https://www.youtube.com/playlist?list=PL1")
        source.lines.trySend(PlaylistLine(PlaylistHeader("List", null, null), PlaylistEntry("a", "A", 600)))
        source.lines.trySend(PlaylistLine(PlaylistHeader("List", null, null), PlaylistEntry("b", "B", 600)))
        awaitListing { it.entries.size == 2 }

        model.playlist.download()
        awaitListing { it.notice != null }
        model.playlist.dismissNotice()
        assertEquals(null, listing().notice)

        model.playlist.download()
        awaitListing { it.notice != null }
        model.playlist.edit { it.toggle("b") }
        assertEquals(null, listing().notice)
        assertEquals(null, listing().queued)
    }

    private fun listing() = model.state.value.preview as PlaylistPreview

    private fun awaitListing(ready: (PlaylistPreview) -> Boolean): PlaylistPreview =
        runBlocking {
            withTimeout(2_000) {
                model.state.first { (it.preview as? PlaylistPreview)?.let(ready) == true }.preview as PlaylistPreview
            }
        }

    private fun line(url: String) = PlaylistLine(PlaylistHeader("List", "Owner", null), PlaylistEntry(url, url))

    private class FakePlaylists : PlaylistSource {
        var lines = Channel<PlaylistLine>(Channel.UNLIMITED)
        val requested = mutableListOf<String>()

        override fun list(url: String): Flow<PlaylistLine> {
            requested += url
            return lines.receiveAsFlow()
        }
    }

    private class SingleVideoEngine : PreviewEngine {
        var failure: PreviewFailure? = null
        var previews = 0

        override suspend fun prepare() = Unit

        override suspend fun thumbnail(url: String) = null

        override suspend fun preview(url: String): MediaPreview {
            previews++
            throw failure ?: PreviewFailure(PreviewError.Unknown)
        }
    }
}
