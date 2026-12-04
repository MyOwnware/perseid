package app.myownware.perseid.feature.player

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.media3.ui.compose.ContentFrame
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.PerseidTheme
import app.myownware.perseid.core.download.SavedMedia
import app.myownware.perseid.core.download.launchSavedMedia

@Composable
internal fun PlayerScreen(
    player: Player,
    item: MediaItem,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    if (item.isVideo) {
        PerseidTheme(dark = true) {
            val text = MaterialTheme.colorScheme.onSurface
            Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = text) {
                VideoPlayer(player, item, onClose)
            }
        }
    } else {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            AudioPlayer(player, item, onClose)
        }
    }
}

@Composable
private fun AudioPlayer(
    player: Player,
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
        PlayerTopBar(player, item, onClose)
        Box(Modifier.weight(1f).widthIn(max = 600.dp), contentAlignment = Alignment.Center) {
            Artwork(
                item.mediaMetadata.artworkUri,
                video = false,
                modifier = Modifier.fillMaxWidth().aspectRatio(ARTWORK_RATIO),
                iconSize = 48.dp,
            )
        }
        PlayerDetails(player, item)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoPlayer(
    player: Player,
    item: MediaItem,
    onClose: () -> Unit,
) {
    var controls by rememberSaveable { mutableStateOf(true) }
    ImmersiveWhile(!controls)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (controls) PlayerTopBar(player, item, onClose, Modifier.padding(horizontal = DesignSize.Gutter))
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = stringResource(R.string.player_toggle_controls),
                ) { controls = !controls },
        ) {
            ContentFrame(player = player, modifier = Modifier.fillMaxSize())
        }
        if (controls) {
            Column(Modifier.padding(horizontal = DesignSize.Gutter, vertical = DesignSize.Section)) {
                PlayerDetails(player, item)
            }
        }
    }
}

@Composable
private fun PlayerDetails(
    player: Player,
    item: MediaItem,
) {
    Column(Modifier.widthIn(max = 600.dp), verticalArrangement = Arrangement.spacedBy(DesignSize.Small)) {
        Text(
            item.title,
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        item.mediaMetadata.artist?.let {
            Text(
                it.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Playback controls follow the media timeline, so they stay left to right in Arabic too.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column {
                SeekBar(player)
                TransportControls(player)
            }
        }
        Spacer(Modifier.padding(DesignSize.Tiny))
    }
}

@Composable
private fun PlayerTopBar(
    player: Player,
    item: MediaItem,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) {
            Icon(painterResource(R.drawable.ic_expand_more), stringResource(R.string.player_collapse))
        }
        Spacer(Modifier.weight(1f))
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
