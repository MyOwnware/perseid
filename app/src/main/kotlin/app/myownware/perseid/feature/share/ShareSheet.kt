package app.myownware.perseid.feature.share

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.PerseidSheet
import app.myownware.perseid.core.design.PrimaryButton
import app.myownware.perseid.core.design.SecondaryButton
import app.myownware.perseid.core.engine.MediaPreview
import app.myownware.perseid.core.engine.PreviewError
import app.myownware.perseid.feature.download.Failure
import app.myownware.perseid.feature.download.FailurePanel
import app.myownware.perseid.feature.download.FixTarget
import app.myownware.perseid.feature.download.PreviewState
import app.myownware.perseid.feature.download.downloadAction
import app.myownware.perseid.feature.download.previewMessage

@Composable
internal fun ShareSheet(
    model: ShareViewModel,
    onClose: () -> Unit,
) {
    val state by model.state.collectAsState()
    val snackbars = remember { SnackbarHostState() }
    PerseidSheet(onDismiss = onClose) {
        Column(
            Modifier
                .padding(horizontal = DesignSize.Gutter)
                .padding(bottom = DesignSize.Section)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(DesignSize.Section),
        ) {
            SheetTitle(state.site)
            val failed = state.failure
            when {
                state.invalid -> {
                    Text(stringResource(R.string.share_invalid), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SecondaryButton(stringResource(R.string.settings_close), onClose, Modifier.fillMaxWidth())
                }

                failed != null -> {
                    ShareFailure(failed, checkNotNull(state.url), model, snackbars)
                    SecondaryButton(stringResource(R.string.settings_close), onClose, Modifier.fillMaxWidth())
                }

                else -> {
                    SharedMedia(state.media)
                    RememberChoice(state.remember, model::setRemember)
                    ShareActions(model)
                }
            }
            SnackbarHost(snackbars)
        }
    }
}

@Composable
private fun SheetTitle(site: String?) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(DesignSize.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
        site?.let {
            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ShareFailure(
    failed: PreviewState.Failed,
    url: String,
    model: ShareViewModel,
    snackbars: SnackbarHostState,
) {
    val failure =
        Failure(
            FixTarget.Preview,
            failed.error.name,
            url,
            failed.detail,
            failed.error == PreviewError.SiteChanged,
            previewMessage(failed.error),
        )
    FailurePanel(failure, model.engineFix, snackbars, preview = true)
}

@Composable
private fun SharedMedia(media: MediaPreview?) {
    val colors = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(DesignSize.RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(THUMBNAIL_WIDTH)
                .aspectRatio(VIDEO_ASPECT_RATIO)
                .clip(MaterialTheme.shapes.small)
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val bitmap = media?.thumbnail
            if (bitmap == null) {
                Icon(painterResource(R.drawable.ic_movie), contentDescription = null, tint = colors.onSurfaceVariant)
            } else {
                Image(bitmap.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.Crop)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DesignSize.Tiny)) {
            Text(
                media?.title ?: stringResource(R.string.share_reading_link),
                color = if (media == null) colors.onSurfaceVariant else colors.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            media?.author?.let {
                Text(it, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun RememberChoice(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = DesignSize.TouchTarget)
            .toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(DesignSize.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, onCheckedChange = null)
        Text(stringResource(R.string.share_remember))
    }
}

@Composable
private fun ShareActions(model: ShareViewModel) {
    val downloadNow = downloadAction(model::downloadNow)
    Row(horizontalArrangement = Arrangement.spacedBy(DesignSize.Small)) {
        SecondaryButton(stringResource(R.string.share_choose_options), model::chooseOptions, Modifier.weight(1f))
        PrimaryButton(stringResource(R.string.share_download_now), downloadNow, Modifier.weight(1f))
    }
}

private val THUMBNAIL_WIDTH = 112.dp
private const val VIDEO_ASPECT_RATIO = 16f / 9f
