package app.myownware.perseid

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import app.myownware.perseid.core.preferences.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NavigationBarTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun navigationAreaMatchesTheTabBarInBothThemes() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val preferences = (instrumentation.targetContext.applicationContext as PerseidApp).container.preferences
        val previousTheme = preferences.state.value.theme
        try {
            for (theme in listOf(AppTheme.Light, AppTheme.Dark)) {
                preferences.setTheme(theme)
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    checkNavigationArea(scenario)
                }
            }
        } finally {
            preferences.setTheme(previousTheme)
        }
    }

    private fun checkNavigationArea(scenario: ActivityScenario<MainActivity>) {
        compose.waitForIdle()
        var inset = 0
        scenario.onActivity { activity ->
            assertFalse(activity.window.isNavigationBarContrastEnforced)
            inset =
                checkNotNull(ViewCompat.getRootWindowInsets(activity.window.decorView))
                    .getInsets(WindowInsetsCompat.Type.navigationBars())
                    .bottom
        }
        assertTrue("Navigation should occupy a bottom inset", inset > 0)
        val screenshot = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            val x = screenshot.width / 20
            val boundary = screenshot.height - inset
            assertEquals(screenshot.getPixel(x, boundary - 3), screenshot.getPixel(x, boundary + inset / 2))
        } finally {
            screenshot.recycle()
        }
    }
}
