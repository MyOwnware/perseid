package app.myownware.perseid

import android.net.TrafficStats
import android.os.Process
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PrivacyNetworkTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun openingDownloadLibraryAndSettingsDoesNotUseTheNetwork() {
        val before = networkBytes()
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText(R.string.download_empty_hint)
            assertEquals("Download", before, networkBytes())
            compose.onNodeWithText(label(R.string.library_title)).performClick()
            waitForText(R.string.library_empty_title)
            assertEquals("Library", before, networkBytes())
            compose.onNodeWithText(label(R.string.settings_title)).performClick()
            waitForText(R.string.settings_downloads)
            assertEquals("Settings", before, networkBytes())
        }
    }

    private fun label(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun waitForText(id: Int) {
        val text = label(id)
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun networkBytes(): Pair<Long, Long> {
        val uid = Process.myUid()
        val counts = TrafficStats.getUidTxBytes(uid) to TrafficStats.getUidRxBytes(uid)
        assertTrue("UID network accounting is unavailable", counts.first >= 0 && counts.second >= 0)
        return counts
    }
}
