package app.myownware.perseid.feature.download

import android.content.ClipboardManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DarkPalette
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.ErrorMessage
import app.myownware.perseid.core.design.PrimaryButton
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.engine.PreviewError
import app.myownware.perseid.feature.library.LibraryViewModel

@Composable
internal fun DownloadScreen(
    model: DownloadViewModel,
    library: () -> LibraryViewModel,
    snackbars: SnackbarHostState,
    onLibrary: () -> Unit,
) {
    val state by model.state.collectAsState()
    LaunchedEffect(model) {
        withFrameNanos { }
        model.warmUp()
    }
    Column(verticalArrangement = Arrangement.spacedBy(DesignSize.Section)) {
        val paste = pasteAction(model)
        LinkInput(state.link, model, paste)
        val start = downloadAction { model.controls.start(model.state.value) }
        val jobs = state.queue.orEmpty()
        val recent = recentDownloads(jobs)
        val queueHasOnlySaved = state.queue?.all { it.state == JobState.Saved } == true
        if (state.link.isBlank() && queueHasOnlySaved && recent.isEmpty()) {
            EmptyDownload(paste)
        }
        PreviewContent(
            state.preview,
            failed = { failed ->
                val failure =
                    Failure(
                        FixTarget.Preview,
                        failed.error.name,
                        state.link,
                        failed.detail,
                        failed.error == PreviewError.SiteChanged,
                        previewMessage(failed.error),
                    )
                FailurePanel(failure, model.engineFix, snackbars, preview = true)
            },
        ) { preview ->
            MediaPreviewCard(preview.media) { MediaSelection(preview, model, start) }
        }
        DownloadStatus(jobs, model.controls, model.engineFix, snackbars) {
            RecentlySaved(recent, library, snackbars, onLibrary)
        }
    }
}

@Composable
private fun EmptyDownload(paste: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tile = if (colors.background == DarkPalette.scheme.background) colors.surface else colors.onPrimary
    Column(
        Modifier.fillMaxWidth().padding(top = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DesignSize.Section),
    ) {
        Image(
            painterResource(R.drawable.perseid_mark),
            contentDescription = null,
            modifier =
                Modifier
                    .size(96.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(tile),
        )
        Text(stringResource(R.string.download_empty_hint), textAlign = TextAlign.Center)
        PrimaryButton(stringResource(R.string.preview_paste), paste, icon = R.drawable.ic_paste)
    }
}

@Composable
private fun pasteAction(model: DownloadViewModel): () -> Unit {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    return {
        focus.clearFocus()
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        model.paste(
            clipboard
                ?.primaryClip
                ?.getItemAt(0)
                ?.text
                ?.toString()
                .orEmpty(),
        )
    }
}

@Composable
private fun LinkInput(
    link: String,
    model: DownloadViewModel,
    paste: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = link,
        onValueChange = model::editLink,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.preview_link_label)) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
        shape = MaterialTheme.shapes.small,
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.onSurface,
                focusedLabelColor = colors.onSurface,
            ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        trailingIcon = {
            TextButton(
                onClick = paste,
                modifier = Modifier.heightIn(min = DesignSize.TouchTarget),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant),
            ) { Text(stringResource(R.string.preview_paste)) }
        },
    )
}

@Composable
internal fun PreviewContent(
    state: PreviewState,
    failed: @Composable (PreviewState.Failed) -> Unit = { ErrorMessage(stringResource(previewMessage(it.error))) {} },
    ready: @Composable (PreviewState.Ready) -> Unit,
) {
    when (state) {
        PreviewState.Empty -> {}

        PreviewState.Invalid -> {
            ErrorMessage(stringResource(R.string.preview_invalid)) {}
        }

        PreviewState.Preparing -> {
            PreviewLoading(R.string.preview_preparing)
        }

        PreviewState.Loading -> {
            PreviewLoading(R.string.preview_loading)
        }

        is PreviewState.Ready -> {
            ready(state)
        }

        is PreviewState.Failed -> {
            failed(state)
        }

        is PlaylistPreview -> {}
    }
}

@Composable
private fun PreviewLoading(label: Int) {
    Row(
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(DesignSize.RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(DesignSize.Icon),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            strokeWidth = 2.dp,
        )
        Text(stringResource(label))
    }
}

private fun previewMessage(error: PreviewError): Int =
    when (error) {
        PreviewError.Offline -> R.string.preview_offline
        PreviewError.Unsupported -> R.string.preview_unsupported
        PreviewError.SignIn -> R.string.preview_sign_in
        PreviewError.InstagramSignIn -> R.string.preview_instagram_sign_in
        PreviewError.NotFound -> R.string.preview_not_found
        PreviewError.SiteChanged -> R.string.site_changed
        PreviewError.Playlist -> R.string.preview_playlist
        PreviewError.Unknown -> R.string.preview_unknown
    }
