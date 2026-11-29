package app.myownware.perseid

import android.net.TrafficStats
import android.os.Build
import android.os.Process
import android.view.View
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import app.myownware.perseid.core.locale.AppLanguage
import app.myownware.perseid.core.locale.changeAppLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class NavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @After
    fun resetLanguage() = setLanguage(AppLanguage.System)

    @Test
    fun englishNavigation() = navigate(AppLanguage.English)

    @Test
    fun frenchNavigation() = navigate(AppLanguage.French)

    @Test
    fun arabicNavigationIsRightToLeft() = navigate(AppLanguage.Arabic)

    @Test
    fun openingAndBrowsingDoesNotUseTheNetwork() {
        val before = networkBytes()
        navigate(AppLanguage.English)
        assertEquals(before, networkBytes())
    }

    private fun networkBytes(): Pair<Long, Long> {
        val uid = Process.myUid()
        val counts = TrafficStats.getUidTxBytes(uid) to TrafficStats.getUidRxBytes(uid)
        assertTrue("UID network accounting is unavailable", counts.first >= 0 && counts.second >= 0)
        return counts
    }

    private fun navigate(language: AppLanguage) {
        setLanguage(language)
        compose.activityRule.scenario.recreate()
        val direction = if (language == AppLanguage.Arabic) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        compose.runOnIdle { assertEquals(direction, compose.activity.resources.configuration.layoutDirection) }
        if (Build.VERSION.SDK_INT >= 34) compose.enableAccessibilityChecks()
        checkText(R.string.download_empty_hint)
        clickNavigation(R.string.library_title)
        checkText(R.string.library_empty_title)
        clickNavigation(R.string.settings_title)
        checkText(R.string.settings_downloads)
    }

    private fun setLanguage(language: AppLanguage) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        changeAppLanguage(instrumentation.targetContext, language)
        instrumentation.waitForIdleSync()
    }

    private fun checkText(id: Int) {
        val text = compose.activity.getString(id)
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text).assertExists()
    }

    private fun clickNavigation(id: Int) = compose.onNodeWithText(compose.activity.getString(id)).performClick()
}
