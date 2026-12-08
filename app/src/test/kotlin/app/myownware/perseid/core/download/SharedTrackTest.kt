package app.myownware.perseid.core.download

import app.myownware.perseid.core.engine.readMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedTrackTest {
    private val metadata =
        readMetadata(
            """
            {"id":"clip","extractor_key":"Youtube","url":"https://media.example.org/best","ext":"mp4","protocol":"https",
             "formats":[
              {"format_id":"140","url":"https://media.example.org/audio","ext":"m4a","protocol":"https","filesize":42},
              {"format_id":"133","url":"https://media.example.org/video.m3u8","ext":"mp4","protocol":"m3u8_native"}
            ]}
            """.trimIndent(),
        )

    @Test
    fun takesTheListedFormatFromTheSharedRead() {
        val track = sharedTrack(metadata, "140")

        assertEquals("m4a", track?.extension)
        assertEquals("https://media.example.org/audio", track?.http?.url.toString())
        assertEquals("Youtube|clip|140", track?.http?.identity)
    }

    @Test
    fun leavesFragmentedFormatsToTheEngine() {
        val track = sharedTrack(metadata, "133")

        assertEquals("mp4", track?.extension)
        assertNull(track?.http)
    }

    @Test
    fun fallsBackWhenTheSharedReadDoesNotListTheFormat() {
        assertNull(sharedTrack(metadata, "137"))
    }
}
