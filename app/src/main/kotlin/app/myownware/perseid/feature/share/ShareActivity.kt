package app.myownware.perseid.feature.share

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.myownware.perseid.PerseidApp
import app.myownware.perseid.core.design.PerseidTheme
import app.myownware.perseid.core.design.isDark
import app.myownware.perseid.core.locale.localizedContext
import app.myownware.perseid.feature.download.DownloadViewModel

class ShareActivity : ComponentActivity() {
    private val download by viewModels<DownloadViewModel> {
        viewModelFactory {
            initializer {
                val container = (application as PerseidApp).container
                DownloadViewModel(container.previewEngine, downloads = { container.downloads }) {
                    container.preferences.state.value
                }
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) accept(intent)
        WindowCompat.enableEdgeToEdge(window)
        val preferences = (application as PerseidApp).container.preferences
        setContent {
            val selected by preferences.state.collectAsState()
            PerseidTheme(dark = selected.theme.isDark()) {
                ShareSheet(download, onClose = ::finish)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        accept(intent)
    }

    private fun accept(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND || intent.type != "text/plain") return
        download.share(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty())
    }
}
