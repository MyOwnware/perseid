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
import kotlinx.coroutines.flow.receiveAsFlow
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
    private val model =
        DownloadViewModel(
            engine,
            scope,
            preferences = { defaults },
            playlists = PlaylistInputs(source) { savedLinks },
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
        model.playlist.selectQuality(VideoQuality.Best)
        model.playlist.toggle("a")

        val listing = model.state.value.preview as PlaylistPreview
        assertEquals(MediaType.Video, listing.type)
        assertEquals(VideoQuality.Best, listing.quality)
        assertEquals(setOf("b"), listing.selected)
        model.playlist.selectNone()
        assertEquals(emptySet<String>(), (model.state.value.preview as PlaylistPreview).selected)
        model.playlist.selectAll()
        assertEquals(setOf("a", "b"), (model.state.value.preview as PlaylistPreview).selected)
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
