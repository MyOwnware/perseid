package app.myownware.perseid.core.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class ErrorReportTest {
    @Test
    fun keepsOnlyTheDomain() {
        assertEquals("youtube.com", siteOf("https://www.youtube.com/watch?v=a1b2c3d4"))
        assertEquals("vimeo.com", siteOf(" https://VIMEO.com/12345 "))
        assertNull(siteOf("not a link"))
    }

    @Test
    fun technicalLineDropsReportTextAndMediaId() {
        val failure = Exception("WARNING: slow\nERROR: [youtube] a1b2c3d4: Unable to extract uploader id$REPORT")
        assertEquals("[youtube] Unable to extract uploader id", technicalLine(failure))
    }

    @Test
    fun technicalLineHidesAnIdRepeatedInTheCause() {
        val failure = Exception("ERROR: 300451: An extractor error has occurred. (caused by KeyError('300451'))$REPORT")
        assertEquals("An extractor error has occurred. (caused by KeyError('<id>'))", technicalLine(failure))
    }

    @Test
    fun copiedDetailsNeverContainTheLinkTitleOrFileName() {
        val failure =
            IOException(
                "wrapper",
                Exception("ERROR: Could not open $URL for $TITLE in /storage/emulated/0/Download/clip.mp4"),
            )
        val report = report(technicalLine(failure, listOf(URL, TITLE)))
        val text = report.text()
        listOf(URL, "a1b2c3d4", TITLE, "clip.mp4", "/storage").forEach { secret ->
            assertFalse("$secret leaked into: $text", text.contains(secret))
        }
    }

    @Test
    fun technicalLineFallsBackToTheErrorKind() {
        assertEquals("IllegalStateException", technicalLine(IllegalStateException()))
        assertNull(technicalLine(null))
    }

    @Test
    fun textListsEveryField() {
        val expected =
            """
            Site: youtube.com
            Error: SiteChanged
            Details: [youtube] Unable to extract uploader id
            App: 1.2.0
            Engine: 2026.11.20
            Android: 16
            Device: Xiaomi Redmi Note 14
            """.trimIndent()
        assertEquals(expected, report("[youtube] Unable to extract uploader id").text())
    }

    @Test
    fun issueLinkFillsTheBugFormWithoutTheMediaLink() {
        val url = report("[youtube] Unable to extract uploader id").issueUrl()
        val expected =
            "https://github.com/MyOwnware/perseid/issues/new?template=bug_report.yml" +
                "&title=youtube.com%3A+site+may+have+changed+%28engine+2026.11.20%29" +
                "&site=youtube.com&error=SiteChanged" +
                "&details=%5Byoutube%5D+Unable+to+extract+uploader+id&app=1.2.0&engine=2026.11.20" +
                "&android=16&device=Xiaomi+Redmi+Note+14"
        assertEquals(expected, url)
        assertFalse(url.contains("a1b2c3d4"))
    }

    private fun report(detail: String?) =
        ErrorReport(siteOf(URL), "SiteChanged", detail, "1.2.0", "2026.11.20", "16", "Xiaomi Redmi Note 14")
}

private const val URL = "https://www.youtube.com/watch?v=a1b2c3d4"
private const val TITLE = "My holiday video"
private const val REPORT =
    "; please report this issue on  https://github.com/yt-dlp/yt-dlp/issues?q= , filling out the appropriate " +
        "issue template. Confirm you are on the latest version using  yt-dlp -U"
