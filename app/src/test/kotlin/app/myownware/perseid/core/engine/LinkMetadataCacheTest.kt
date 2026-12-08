package app.myownware.perseid.core.engine

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class LinkMetadataCacheTest {
    private var time = 0L
    private val cache = LinkMetadataCache { time }
    private val first = readMetadata("""{"id":"first"}""")
    private val second = readMetadata("""{"id":"second"}""")

    @Test
    fun reusesAReadOfTheSameLinkAndClient() {
        cache.put(LINK, "visionos", first)
        time += 9 * 60 * 1000L

        assertSame(first, cache.get(LINK, "visionos"))
        assertNull(cache.get(LINK, "default"))
        assertNull(cache.get(LINK, null))
    }

    @Test
    fun treatsCaseAndFragmentChangesAsTheSameLink() {
        cache.put("https://www.youtube.com/watch?v=abc", null, first)

        assertSame(first, cache.get(" HTTPS://WWW.YouTube.com/watch?v=abc#t=10 ", null))
        assertNull(cache.get("https://www.youtube.com/watch?v=ABC", null))
    }

    @Test
    fun forgetsReadsAfterTenMinutes() {
        cache.put(LINK, null, first)
        time += 10 * 60 * 1000L + 1

        assertNull(cache.get(LINK, null))
    }

    @Test
    fun keepsOnlyTheMostRecentLinks() {
        for (index in 1..5) cache.put("$LINK$index", null, first)

        assertNull(cache.get("${LINK}1", null))
        assertSame(first, cache.get("${LINK}5", null))
    }

    @Test
    fun clearForgetsEveryRead() {
        cache.put(LINK, null, first)
        cache.clear()

        assertNull(cache.get(LINK, null))
    }

    @Test
    fun readsTheLinkOnceForSeveralTracks() {
        var reads = 0

        suspend fun read() =
            cache.read(LINK, null) {
                reads++
                second
            }

        runBlocking { repeat(2) { assertSame(second, read()) } }

        assertEquals(1, reads)
    }

    @Test
    fun youtubeFallbackReusesBothClientReads() {
        val attempts = mutableListOf<String>()
        val unplayable = readMetadata("""{"title":"Video","formats":[]}""")

        suspend fun read() =
            youtubePreviewMetadata { client ->
                cache.read(LINK, client) {
                    attempts += client
                    if (client == "visionos") unplayable else second
                }
            }

        val results = runBlocking { List(2) { read() } }

        assertEquals(listOf("visionos", "default"), attempts)
        assertEquals(List(2) { second to "default" }, results)
    }

    private companion object {
        const val LINK = "https://www.youtube.com/watch?v=abc"
    }
}
