package app.myownware.perseid.core.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewErrorTest {
    @Test
    fun mapsEngineFailuresToSafeCategories() {
        val examples =
            mapOf(
                "Temporary failure in name resolution" to PreviewError.Offline,
                "Unsupported URL" to PreviewError.Unsupported,
                "This video is private. Sign in" to PreviewError.SignIn,
                "HTTP Error 404: Not Found" to PreviewError.NotFound,
                "unrecognized extractor response" to PreviewError.Unknown,
            )
        examples.forEach { (message, expected) -> assertEquals(expected, classifyPreviewError(message)) }
    }

    @Test
    fun givesInstagramSignInItsOwnMessage() {
        val message = "Log in to access this content"
        assertEquals(PreviewError.InstagramSignIn, classifyPreviewError(message, "www.instagram.com"))
        assertEquals(PreviewError.SignIn, classifyPreviewError(message, "notinstagram.com"))
        assertEquals(PreviewError.NotFound, classifyPreviewError("HTTP Error 404", "www.instagram.com"))
    }

    @Test
    fun classifiesRealEngineErrors() {
        val examples =
            mapOf(
                OFFLINE to PreviewError.Offline,
                "ERROR: Unsupported URL: https://example.org/page" to PreviewError.Unsupported,
                BOT_CHECK to PreviewError.SignIn,
                "ERROR: [youtube] a1b2c3: Private video. Sign in if you've been granted access to this video" to
                    PreviewError.SignIn,
                "ERROR: [youtube] a1b2c3: Video unavailable. This video has been removed by the uploader" to
                    PreviewError.NotFound,
                "ERROR: 300451: An extractor error has occurred. (caused by KeyError('300451'))$REPORT" to
                    PreviewError.SiteChanged,
                "ERROR: [youtube] a1b2c3: Unable to extract uploader id$REPORT" to PreviewError.SiteChanged,
            )
        examples.forEach { (message, expected) -> assertEquals(message, expected, classifyPreviewError(message)) }
    }

    @Test
    fun instagramEmptyResponseIsSignInNotSiteChange() {
        assertEquals(PreviewError.InstagramSignIn, classifyPreviewError(INSTAGRAM_EMPTY, "www.instagram.com"))
    }
}

private const val REPORT =
    "; please report this issue on  https://github.com/yt-dlp/yt-dlp/issues?q= , filling out the appropriate " +
        "issue template. Confirm you are on the latest version using  yt-dlp -U"

private const val OFFLINE =
    "ERROR: [generic] Unable to download webpage: <urlopen error [Errno 7] No address associated with hostname> " +
        "(caused by TransportError('<urlopen error [Errno 7] No address associated with hostname>'))"

private const val BOT_CHECK =
    "ERROR: [youtube] a1b2c3: Sign in to confirm you’re not a bot. Use --cookies-from-browser or --cookies " +
        "for the authentication."

private const val INSTAGRAM_EMPTY =
    "ERROR: [Instagram] DY0pdAjKua2: Instagram sent an empty media response. Check if this post is accessible " +
        "in your browser without being logged-in. If it is not, then use --cookies-from-browser or --cookies for " +
        "the authentication. Otherwise, if the post is accessible in browser without being logged-in, please " +
        "report this issue on  https://github.com/yt-dlp/yt-dlp/issues?q= , filling out the appropriate issue " +
        "template. Confirm you are on the latest version using  yt-dlp -U"
