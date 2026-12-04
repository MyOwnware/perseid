package app.myownware.perseid

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.myownware.perseid.core.design.DesignMotion
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.PerseidTopBar
import app.myownware.perseid.feature.download.DownloadScreen
import app.myownware.perseid.feature.download.DownloadViewModel
import app.myownware.perseid.feature.library.LibraryScreen
import app.myownware.perseid.feature.library.LibraryTopBar
import app.myownware.perseid.feature.library.LibraryViewModel
import app.myownware.perseid.feature.player.PlayerBar

private enum class Destination(
    val title: Int,
    val icon: Int,
) {
    Download(R.string.download_title, R.drawable.ic_download),
    Library(R.string.library_title, R.drawable.ic_video_library),
    Settings(R.string.settings_title, R.drawable.ic_settings),
    Storage(R.string.settings_storage_details, R.drawable.ic_settings),
}

@Composable
internal fun PerseidShell(
    download: DownloadViewModel,
    library: () -> LibraryViewModel,
    settingsContent: @Composable (() -> Unit) -> Unit,
    storageContent: @Composable () -> Unit,
) {
    var destination by rememberSaveable { mutableStateOf(Destination.Download) }
    val state by download.state.collectAsState()
    val snackbars = remember { SnackbarHostState() }
    var handledShare by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(state.shareRevision) {
        if (state.shareRevision != handledShare) {
            destination = Destination.Download
            handledShare = state.shareRevision
        }
    }
    val inStorage = destination == Destination.Storage
    val closeStorage: (() -> Unit)? = if (inStorage) ({ destination = Destination.Settings }) else null
    BackHandler(destination != Destination.Download) {
        destination = if (inStorage) Destination.Settings else Destination.Download
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
        topBar = { ShellTopBar(destination, library, closeStorage) },
        snackbarHost = { SnackbarHost(snackbars) },
        bottomBar = {
            Column {
                PlayerBar()
                DestinationBar(if (inStorage) Destination.Settings else destination) { destination = it }
            }
        },
    ) { insets ->
        Box(
            Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (destination == Destination.Library) {
                LibraryScreen(
                    library(),
                    snackbars,
                    onDownload = { destination = Destination.Download },
                    modifier =
                        Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .padding(horizontal = DesignSize.Gutter, vertical = DesignSize.Section),
                )
            } else {
                DestinationContent(
                    destination,
                    settingsContent = { settingsContent { destination = Destination.Storage } },
                    storageContent = storageContent,
                    downloadContent = {
                        DownloadScreen(download, library, snackbars) { destination = Destination.Library }
                    },
                )
            }
        }
    }
}

@Composable
private fun ShellTopBar(
    destination: Destination,
    library: () -> LibraryViewModel,
    closeStorage: (() -> Unit)?,
) {
    if (destination == Destination.Library) {
        LibraryTopBar(library(), stringResource(destination.title))
    } else {
        PerseidTopBar(stringResource(destination.title), onBack = closeStorage)
    }
}

@Composable
private fun DestinationContent(
    destination: Destination,
    settingsContent: @Composable () -> Unit,
    storageContent: @Composable () -> Unit,
    downloadContent: @Composable () -> Unit,
) {
    val scroll = key(destination == Destination.Storage) { rememberScrollState() }
    Column(
        Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .verticalScroll(scroll)
            .padding(horizontal = DesignSize.Gutter, vertical = DesignSize.Section),
    ) {
        when (destination) {
            Destination.Download -> downloadContent()
            Destination.Library -> Unit
            Destination.Settings -> settingsContent()
            Destination.Storage -> storageContent()
        }
    }
}

@Composable
private fun DestinationBar(
    selected: Destination,
    onSelect: (Destination) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(colors.surface)) {
        HorizontalDivider(color = colors.outline.copy(alpha = 0.3f))
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .windowInsetsPadding(WindowInsets.navigationBars)
                .selectableGroup(),
        ) {
            for (tab in listOf(Destination.Download, Destination.Library, Destination.Settings)) {
                DestinationTab(tab, tab == selected, { onSelect(tab) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DestinationTab(
    tab: Destination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val tint by animateColorAsState(
        if (selected) colors.onSurface else colors.onSurfaceVariant,
        animationSpec = tween(DesignMotion.SELECTION_MILLIS),
        label = "destination selection",
    )
    Column(
        modifier
            .heightIn(min = 64.dp)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .padding(bottom = DesignSize.Small),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DesignSize.Tiny),
    ) {
        Box(
            Modifier
                .width(28.dp)
                .height(DesignSize.Tiny)
                .background(if (selected) colors.primary else Color.Transparent),
        )
        Icon(
            painterResource(tab.icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(DesignSize.Icon),
        )
        Text(
            stringResource(tab.title),
            color = tint,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}
