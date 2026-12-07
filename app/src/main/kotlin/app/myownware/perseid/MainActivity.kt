package app.myownware.perseid

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
import android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.doOnAttach
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.myownware.perseid.core.design.PerseidTheme
import app.myownware.perseid.core.design.isDark
import app.myownware.perseid.core.download.SHOW_DOWNLOAD
import app.myownware.perseid.core.locale.AppLanguage
import app.myownware.perseid.core.locale.appLanguage
import app.myownware.perseid.core.locale.changeAppLanguage
import app.myownware.perseid.core.locale.localizedContext
import app.myownware.perseid.feature.download.DownloadViewModel
import app.myownware.perseid.feature.library.LibraryViewModel
import app.myownware.perseid.feature.player.PlayerHost
import app.myownware.perseid.feature.settings.AppUpdateSettings
import app.myownware.perseid.feature.settings.EngineUpdateViewModel
import app.myownware.perseid.feature.settings.SettingsScreen
import app.myownware.perseid.feature.settings.SettingsSections
import app.myownware.perseid.feature.settings.StorageSection
import app.myownware.perseid.feature.settings.StorageViewModel
import app.myownware.perseid.feature.update.UpdateBanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val download by viewModels<DownloadViewModel> {
        viewModelFactory {
            initializer {
                val container = (application as PerseidApp).container
                DownloadViewModel(
                    container.previewEngine,
                    downloads = { container.downloads },
                    preferences = { container.preferences.state.value },
                    engineControl = { container.engineUpdater },
                    playlists = container.playlists,
                )
            }
        }
    }

    private val library by viewModels<LibraryViewModel> {
        viewModelFactory {
            initializer {
                val container = (application as PerseidApp).container
                LibraryViewModel(container.library, container.folders)
            }
        }
    }

    private val engineUpdate by viewModels<EngineUpdateViewModel> {
        viewModelFactory {
            initializer { EngineUpdateViewModel((application as PerseidApp).container.engineUpdater) }
        }
    }

    private val storage by viewModels<StorageViewModel> {
        viewModelFactory {
            initializer {
                val container = (application as PerseidApp).container
                StorageViewModel(container.downloads.storage, container.library::deleteAll)
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) acceptShare(intent)
        WindowCompat.enableEdgeToEdge(window)
        window.isNavigationBarContrastEnforced = false
        val preferences = (application as PerseidApp).container.preferences
        val updates = (application as PerseidApp).container.updates
        setContent {
            val selected by preferences.state.collectAsState()
            val dark = selected.theme.isDark()
            SideEffect { updateSystemBars(dark) }
            PerseidTheme(dark = dark) {
                PlayerHost {
                    PerseidShell(
                        download,
                        { library },
                        settingsContent = {
                            val sections = SettingsSections({ StorageSection(storage) }, { AppUpdateSettings(updates) })
                            SettingsScreen(appLanguage(this), ::selectLanguage, engineUpdate, preferences, sections)
                        },
                        updateBanner = { UpdateBanner(updates) },
                    )
                }
            }
        }
    }

    private fun updateSystemBars(dark: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val lightBars = APPEARANCE_LIGHT_STATUS_BARS or APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (dark) 0 else lightBars, lightBars)
        } else {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val updates = (application as PerseidApp).container.updates
        lifecycleScope.launch { updates.checkIfDue() }
    }

    override fun onResume() {
        super.onResume()
        window.decorView.doOnAttach { view ->
            if (view.isHardwareAccelerated) {
                view.viewTreeObserver.registerFrameCommitCallback(::resumeDownloads)
                view.invalidate()
            } else {
                view.post(::resumeDownloads)
            }
        }
    }

    private fun resumeDownloads() {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        download.observeQueue()
        lifecycleScope.launch(Dispatchers.IO) { (application as PerseidApp).container.downloads.reconcile() }
    }

    override fun onStop() {
        super.onStop()
        engineUpdate.close()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptShare(intent)
    }

    private fun acceptShare(intent: Intent) {
        if (intent.action == SHOW_DOWNLOAD) download.share(intent.getStringExtra(Intent.EXTRA_TEXT))
    }

    private fun selectLanguage(choice: AppLanguage) {
        if (choice == appLanguage(this)) return
        changeAppLanguage(this, choice)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) recreate()
    }
}
