package app.myownware.perseid.feature.share

import android.graphics.Bitmap
import app.myownware.perseid.core.engine.MediaPreview
import app.myownware.perseid.core.engine.PreviewEngine
import app.myownware.perseid.core.engine.PreviewError
import app.myownware.perseid.core.engine.PreviewFailure
import app.myownware.perseid.core.preferences.Preferences
import app.myownware.perseid.core.preferences.ShareChoice
import app.myownware.perseid.feature.download.PreviewState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareViewModelTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val engine = FakeEngine()
    private var preferences = Preferences()
    private val remembered = mutableListOf<ShareChoice>()
    private val queued = mutableListOf<Pair<String, String>>()
    private val model =
        ShareViewModel(
            engine,
            preferences = { preferences },
            rememberChoice = { remembered += it },
            queue = { url, site, _ -> queued += url to site },
            scope = scope,
        )

    @After
    fun close() {
        scope.cancel()
    }

    @Test
    fun showsTheSiteAtOnceThenTheDetailsWhenTheyArrive() {
        model.accept("Look at this https://www.youtube.com/watch?v=abc")
        assertTrue(model.state.value.sheet)
        assertEquals("youtube.com", model.state.value.site)
        assertNull(model.state.value.media)

        engine.result.complete(MediaPreview("Clip", thumbnailUrl = "https://i.example/t.jpg"))
        assertEquals(
            "Clip",
            model.state.value.media
                ?.title,
        )
        assertNull(
            model.state.value.media
                ?.thumbnail,
        )
    }

    @Test
    fun anUnsupportedSiteShowsItsErrorInsteadOfReading() {
        model.accept("https://example.org/video")
        engine.result.completeExceptionally(PreviewFailure(PreviewError.Unsupported))
        assertTrue(model.state.value.sheet)
        assertEquals("example.org", model.state.value.site)
        assertEquals(
            PreviewError.Unsupported,
            model.state.value.failure
                ?.error,
        )
        assertNull(model.state.value.media)
    }

    @Test
    fun beingOfflineShowsItsErrorWithTheEngineLine() {
        model.accept("https://example.org/video")
        val cause = IllegalStateException("ERROR: Unable to download webpage: network is unreachable")
        engine.result.completeExceptionally(PreviewFailure(PreviewError.Offline, cause))
        assertEquals(
            PreviewState.Failed(PreviewError.Offline, "Unable to download webpage: network is unreachable"),
            model.state.value.failure,
        )
        assertNull(model.state.value.outcome)
    }

    @Test
    fun downloadNowQueuesWithoutWaitingForDetailsAndCloses() {
        model.accept("https://example.org/video")
        model.downloadNow()
        assertEquals(listOf("https://example.org/video" to "example.org"), queued)
        assertEquals(ShareOutcome.Queued, model.state.value.outcome)
        assertTrue(engine.cancelled)
        assertEquals(emptyList<ShareChoice>(), remembered)
    }

    @Test
    fun rememberMyChoiceSavesTheChosenAction() {
        model.accept("https://example.org/video")
        model.setRemember(true)
        model.chooseOptions()
        assertEquals(listOf(ShareChoice.ChooseOptions), remembered)
        assertEquals(ShareOutcome.Options("https://example.org/video"), model.state.value.outcome)
    }

    @Test
    fun aRememberedDownloadNowSkipsTheSheet() {
        preferences = Preferences(share = ShareChoice.DownloadNow)
        model.accept("https://example.org/video")
        assertFalse(model.state.value.sheet)
        assertEquals(1, queued.size)
        assertEquals(ShareOutcome.Queued, model.state.value.outcome)
    }

    @Test
    fun aRememberedChooseOptionsOpensTheDownloadScreen() {
        preferences = Preferences(share = ShareChoice.ChooseOptions)
        model.accept("https://example.org/video")
        assertFalse(model.state.value.sheet)
        assertEquals(ShareOutcome.Options("https://example.org/video"), model.state.value.outcome)
    }

    @Test
    fun aPlaylistAlwaysOpensTheDownloadScreen() {
        preferences = Preferences(share = ShareChoice.DownloadNow)
        model.accept("https://www.youtube.com/playlist?list=PL123")
        assertFalse(model.state.value.sheet)
        assertEquals(emptyList<Pair<String, String>>(), queued)
        assertEquals(ShareOutcome.Options("https://www.youtube.com/playlist?list=PL123"), model.state.value.outcome)
    }

    @Test
    fun aLinkFoundToBeAPlaylistOpensTheDownloadScreen() {
        model.accept("https://www.zdf.de/serien/die-bergretter-104?staffel=2")
        engine.result.completeExceptionally(PreviewFailure(PreviewError.Playlist))
        assertEquals(
            ShareOutcome.Options("https://www.zdf.de/serien/die-bergretter-104?staffel=2"),
            model.state.value.outcome,
        )
        assertEquals(emptyList<Pair<String, String>>(), queued)
    }

    @Test
    fun aSharedMixDownloadsTheVideoItStartedFrom() {
        preferences = Preferences(share = ShareChoice.DownloadNow)
        model.accept("https://www.youtube.com/playlist?list=RD1C_zuHf6lP4")
        assertEquals(listOf("https://www.youtube.com/watch?v=1C_zuHf6lP4" to "youtube.com"), queued)
    }

    @Test
    fun textWithoutALinkShowsAMessageAndQueuesNothing() {
        for (text in listOf(null, "", "just words", "ftp://example.org/file", "https://user@example.org/x")) {
            model.accept(text)
            assertTrue(text, model.state.value.invalid)
            assertTrue(model.state.value.sheet)
            model.downloadNow()
            model.chooseOptions()
            assertNull(model.state.value.outcome)
        }
        assertEquals(emptyList<Pair<String, String>>(), queued)
    }

    private class FakeEngine : PreviewEngine {
        val result = CompletableDeferred<MediaPreview>()
        var cancelled = false

        override suspend fun prepare() = Unit

        override suspend fun thumbnail(url: String): Bitmap? = null

        override suspend fun preview(url: String): MediaPreview =
            try {
                result.await()
            } finally {
                if (!result.isCompleted) cancelled = true
            }
    }
}
