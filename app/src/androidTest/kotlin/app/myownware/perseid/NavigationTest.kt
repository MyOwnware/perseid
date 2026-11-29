package app.myownware.perseid

import android.os.Build
import android.view.View
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import app.myownware.perseid.core.locale.AppLanguage
import app.myownware.perseid.core.locale.changeAppLanguage
import app.myownware.perseid.core.locale.localizedContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class NavigationTest {
    @get:Rule val compose = createEmptyComposeRule()

    @After
    fun resetLanguage() = setLanguage(AppLanguage.System)

    @Test
    fun englishNavigation() = navigate(AppLanguage.English)

    @Test
    fun frenchNavigation() = navigate(AppLanguage.French)

    @Test
    fun arabicNavigationIsRightToLeft() = navigate(AppLanguage.Arabic)

    private fun navigate(language: AppLanguage) {
        setLanguage(language)
        val direction = if (language == AppLanguage.Arabic) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { assertEquals(direction, it.resources.configuration.layoutDirection) }
            checkScreens()
        }
    }

    private fun checkScreens() {
        if (Build.VERSION.SDK_INT >= 34) compose.enableAccessibilityChecks()
        checkText(R.string.download_empty_hint)
        clickNavigation(R.string.library_title)
        checkText(R.string.library_empty_title)
        clickNavigation(R.string.settings_title)
        checkText(R.string.settings_downloads)
        checkStorageDetails()
        checkSettingsDialog(R.string.settings_theme, R.string.settings_theme_dark)
        checkSettingsDialog(R.string.settings_default_choice, R.string.media_audio)
        checkSettingsDialog(R.string.settings_default_quality, R.string.settings_quality_best)
        checkSettingsDialog(R.string.settings_privacy, R.string.settings_privacy_summary)
        checkSettingsDialog(R.string.settings_licenses, R.string.settings_license_apache)
        checkSettingsDialog(R.string.settings_about, R.string.settings_about_license)
    }

    private fun checkStorageDetails() {
        val details = label(R.string.settings_storage_summary).substringAfter('·').trim()
        compose.onNodeWithText(details, substring = true).performScrollTo().performClick()
        checkText(R.string.settings_storage_details)
        val savedPath = label(R.string.settings_storage_path).substringBefore("%1\$s").trim()
        compose.onNodeWithText(savedPath, substring = true).assertExists()
        compose.onNodeWithContentDescription(label(R.string.settings_back)).performClick()
        checkText(R.string.settings_downloads)
    }

    private fun checkSettingsDialog(
        title: Int,
        detail: Int,
    ) {
        compose.onNodeWithText(label(title)).performScrollTo().performClick()
        checkText(detail)
        compose.onNodeWithText(label(R.string.settings_close)).performClick()
    }

    private fun setLanguage(language: AppLanguage) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        changeAppLanguage(instrumentation.targetContext, language)
        instrumentation.waitForIdleSync()
    }

    private fun checkText(id: Int) {
        val text = label(id)
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text).assertExists()
    }

    private fun clickNavigation(id: Int) = compose.onNodeWithText(label(id)).performClick()

    private fun label(id: Int): String {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return localizedContext(context).getString(id)
    }
}
