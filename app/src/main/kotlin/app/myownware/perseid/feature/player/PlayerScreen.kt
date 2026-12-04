package app.myownware.perseid.feature.player

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.PerseidTheme
import app.myownware.perseid.core.download.SavedMedia
import app.myownware.perseid.core.download.launchSavedMedia

@Composable
internal fun PlayerScreen(
    playback: Playback,
    item: MediaItem,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    if (item.isVideo) {
        PerseidTheme(dark = true) {
            val text = MaterialTheme.colorScheme.onSurface
            Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = text) {
                VideoPlayer(playback, item, onClose)
            }
        }
    } else {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            AudioPlayer(playback, item, onClose)
        }
    }
}

@Composable
private fun AudioPlayer(
    playback: Playback,
    item: MediaItem,
    onClose: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = DesignSize.Gutter, vertical = DesignSize.Section),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlayerTopBar(playback.player, item, onClose)
        Box(Modifier.weight(1f).widthIn(max = 600.dp), contentAlignment = Alignment.Center) {
            Artwork(
                item.mediaMetadata.artworkUri,
                video = false,
                modifier = Modifier.fillMaxWidth().aspectRatio(ARTWORK_RATIO),
                iconSize = 48.dp,
            )
        }
        PlayerDetails(playback, item)
    }
}

@Composable
private fun VideoPlayer(
    playback: Playback,
    item: MediaItem,
    onClose: () -> Unit,
) {
    var controls by rememberSaveable { mutableStateOf(true) }
    ImmersiveWhile(!controls)
    val rotate = rememberScreenRotation()
    val topBar: @Composable (Modifier) -> Unit = { modifier ->
        PlayerTopBar(playback.player, item, onClose, modifier.padding(horizontal = DesignSize.Gutter)) {
            IconButton(onClick = rotate) {
                Icon(painterResource(R.drawable.ic_screen_rotation), stringResource(R.string.player_rotate))
            }
        }
    }
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        Box(Modifier.fillMaxSize()) {
            VideoSurface(playback.player, Modifier.fillMaxSize()) { controls = !controls }
            if (controls) LandscapeControls(playback, item, topBar)
        }
    } else {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            if (controls) topBar(Modifier)
            VideoSurface(playback.player, Modifier.weight(1f).fillMaxWidth()) { controls = !controls }
            if (controls) {
                Column(Modifier.padding(horizontal = DesignSize.Gutter, vertical = DesignSize.Section)) {
                    PlayerDetails(playback, item)
                }
            }
        }
    }
}

// The video stays visible behind the controls, so they sit on a solid scrim instead of taking its space.
@Composable
private fun LandscapeControls(
    playback: Playback,
    item: MediaItem,
    topBar: @Composable (Modifier) -> Unit,
) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        topBar(Modifier.background(Scrim, MaterialTheme.shapes.medium))
        Spacer(Modifier.weight(1f))
        Column(
            Modifier
                .padding(horizontal = DesignSize.Gutter)
                .background(Scrim, MaterialTheme.shapes.medium)
                .padding(DesignSize.Small),
        ) {
            PlayerDetails(playback, item, compact = true)
        }
    }
}

@Composable
private fun PlayerDetails(
    playback: Playback,
    item: MediaItem,
    compact: Boolean = false,
) {
    Column(Modifier.widthIn(max = 600.dp), verticalArrangement = Arrangement.spacedBy(DesignSize.Small)) {
        Text(
            item.title,
            Modifier.fillMaxWidth(),
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Start,
            maxLines = if (compact) 1 else 2,
            overflow = TextOverflow.Ellipsis,
        )
        item.mediaMetadata.artist?.takeUnless { compact }?.let {
            Text(
                it.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Playback controls follow the media timeline, so they stay left to right in Arabic too.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column {
                SeekBar(playback.player)
                TransportControls(playback.player)
            }
        }
        PlayerOptions(playback)
        if (!compact) Spacer(Modifier.padding(DesignSize.Tiny))
    }
}

@Composable
private fun PlayerTopBar(
    player: Player,
    item: MediaItem,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) {
            Icon(painterResource(R.drawable.ic_expand_more), stringResource(R.string.player_collapse))
        }
        Spacer(Modifier.weight(1f))
        actions()
        val media = item.localConfiguration?.let { SavedMedia(it.uri, it.mimeType ?: "*/*") }
        if (media != null) {
            IconButton(onClick = {
                player.pause()
                launchSavedMedia(context, media, share = false)
            }) {
                Icon(painterResource(R.drawable.ic_open_in_new), stringResource(R.string.player_open_with))
            }
        }
    }
}

@Composable
private fun ImmersiveWhile(hidden: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, hidden) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val lightBars = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hidden) bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars())
            bars.isAppearanceLightStatusBars = lightBars
            bars.isAppearanceLightNavigationBars = lightBars
        }
    }
}

private const val ARTWORK_RATIO = 16f / 9f
private val Scrim = Color.Black.copy(alpha = 0.6f)
