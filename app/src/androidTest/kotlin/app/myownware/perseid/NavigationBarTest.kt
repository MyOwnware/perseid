package app.myownware.perseid

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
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
    fun systemBarAppearanceAndNavigationBackgroundFollowTheAppTheme() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val preferences = (instrumentation.targetContext.applicationContext as PerseidApp).container.preferences
        val previousTheme = preferences.state.value.theme
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                for (theme in listOf(AppTheme.Light, AppTheme.Dark, AppTheme.Light)) {
                    scenario.onActivity { preferences.setTheme(theme) }
                    checkSystemBars(scenario, light = theme == AppTheme.Light)
                }
            } finally {
                scenario.onActivity { preferences.setTheme(previousTheme) }
            }
        }
    }

    private fun checkSystemBars(
        scenario: ActivityScenario<MainActivity>,
        light: Boolean,
    ) {
        compose.waitForIdle()
        var inset = 0
        scenario.onActivity { activity ->
            val window = activity.window
            assertFalse(window.isNavigationBarContrastEnforced)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            assertEquals("Status bar icon appearance", light, controller.isAppearanceLightStatusBars)
            assertEquals("Navigation bar icon appearance", light, controller.isAppearanceLightNavigationBars)
            inset =
                checkNotNull(ViewCompat.getRootWindowInsets(activity.window.decorView))
                    .getInsets(WindowInsetsCompat.Type.navigationBars())
                    .bottom
        }
        assertTrue("Navigation should occupy a bottom inset", inset > 0)
        compose.waitUntil(5_000) { navigationBackgroundMatches(inset) }
    }

    private fun navigationBackgroundMatches(inset: Int): Boolean {
        val screenshot = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        return try {
            val x = screenshot.width / 20
            val boundary = screenshot.height - inset
            screenshot.getPixel(x, boundary - 3) == screenshot.getPixel(x, boundary + inset / 2)
        } finally {
            screenshot.recycle()
        }
    }
}
