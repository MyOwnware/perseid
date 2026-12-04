package app.myownware.perseid.core.locale

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class LanguageTest {
    @Test
    fun systemChoiceKeepsSupportedRegion() {
        val canadianFrench = Locale.CANADA_FRENCH
        assertEquals(canadianFrench, effectiveLocale(AppLanguage.System, canadianFrench))
        val egyptianArabic = Locale.forLanguageTag("ar-EG")
        assertEquals(egyptianArabic, effectiveLocale(AppLanguage.System, egyptianArabic))
    }

    @Test
    fun unsupportedSystemLanguageFallsBackToFrench() {
        assertEquals(Locale.FRENCH, effectiveLocale(AppLanguage.System, Locale.GERMAN))
    }

    @Test
    fun explicitChoiceOverridesThePhone() {
        assertEquals(Locale.ENGLISH, effectiveLocale(AppLanguage.English, Locale.FRENCH))
    }

    @Test
    fun percentageFollowsTheLocale() {
        assertEquals("46%", formatPercent(0.46f, Locale.ENGLISH))
        assertEquals("46\u00a0%", formatPercent(0.46f, Locale.FRENCH))
        assertEquals("46%", formatPercent(0.46f, Locale.forLanguageTag("ar-EG")))
    }

    @Test
    fun speedUsesTheLocaleSeparatorWithWesternDigits() {
        assertEquals("1.5\u00D7", formatSpeed(1.5f, Locale.ENGLISH))
        assertEquals("1,25\u00D7", formatSpeed(1.25f, Locale.FRENCH))
        assertEquals("2\u00D7", formatSpeed(2f, Locale.FRENCH))
        assertEquals("0.75\u00D7", formatSpeed(0.75f, Locale.forLanguageTag("ar-EG")).replace('\u066B', '.'))
    }
}
