package app.myownware.perseid.feature.share

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.myownware.perseid.MainActivity
import app.myownware.perseid.PerseidApp
import app.myownware.perseid.core.design.PerseidTheme
import app.myownware.perseid.core.design.isDark
import app.myownware.perseid.core.download.SHOW_DOWNLOAD
import app.myownware.perseid.core.engine.DownloadRequest
import app.myownware.perseid.core.locale.localizedContext

class ShareActivity : ComponentActivity() {
    private val share by viewModels<ShareViewModel> {
        viewModelFactory {
            initializer {
                val container = (application as PerseidApp).container
                ShareViewModel(
                    container.previewEngine,
                    preferences = { container.preferences.state.value },
                    rememberChoice = container.preferences::setShare,
                    queue = { url, site, defaults ->
                        val request = DownloadRequest(url, defaults.choice, emptyList(), site, null, null)
                        container.downloads.start(request, null, defaults.quality)
                    },
                    engineControl = { container.engineUpdater },
                )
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
            val state by share.state.collectAsState()
            LaunchedEffect(state.outcome) { state.outcome?.let(::finishWith) }
            PerseidTheme(dark = selected.theme.isDark()) {
                if (state.sheet && state.outcome == null) ShareSheet(share, onClose = ::finish)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        accept(intent)
    }

    private fun accept(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND || intent.type != "text/plain") return
        share.accept(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString())
    }

    private fun finishWith(outcome: ShareOutcome) {
        if (outcome is ShareOutcome.Options) {
            val open =
                Intent(this, MainActivity::class.java)
                    .setAction(SHOW_DOWNLOAD)
                    .putExtra(Intent.EXTRA_TEXT, outcome.url)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            startActivity(open)
        }
        finish()
    }
}
