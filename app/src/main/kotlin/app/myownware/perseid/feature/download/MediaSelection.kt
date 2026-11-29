package app.myownware.perseid.feature.download

import android.view.HapticFeedbackConstants
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.MediaChoice
import app.myownware.perseid.core.design.MediaChoiceControl
import app.myownware.perseid.core.design.PrimaryButton
import app.myownware.perseid.core.engine.MediaOption
import app.myownware.perseid.core.engine.MediaType
import app.myownware.perseid.core.engine.TrackMerge
import app.myownware.perseid.core.locale.formatFileSize
import app.myownware.perseid.core.locale.formatVideoResolution
import app.myownware.perseid.core.locale.ltrToken

@Composable
internal fun MediaSelection(
    preview: PreviewState.Ready,
    model: DownloadViewModel,
    onDownload: () -> Unit,
) {
    val type = preview.type
    val view = LocalView.current
    MediaTypePicker(preview, model::selectType)
    Crossfade(type, animationSpec = tween(durationMillis = TYPE_TRANSITION_MILLIS), label = "Media type") { shown ->
        when (shown) {
            MediaType.Video -> {
                VideoOptions(preview, model::selectVideo)
            }

            MediaType.Audio -> {
                preview.media.options.audio
                    ?.let { Text(optionLabel(it, R.string.download_best_audio)) }
            }
        }
    }
    val label = if (type == MediaType.Video) R.string.download_video else R.string.download_audio
    PrimaryButton(
        label = stringResource(label),
        enabled = preview.selectedOption != null,
        modifier = Modifier.fillMaxWidth(),
        icon = R.drawable.ic_download,
        onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            onDownload()
        },
    )
}

@Composable
private fun MediaTypePicker(
    preview: PreviewState.Ready,
    onSelect: (MediaType) -> Unit,
) {
    val options = preview.media.options
    if (options.video.isEmpty() && options.audio == null) return
    val disabledChoice =
        when {
            options.video.isEmpty() -> MediaChoice.Video
            options.audio == null -> MediaChoice.Audio
            else -> null
        }
    MediaChoiceControl(
        choice = if (preview.type == MediaType.Video) MediaChoice.Video else MediaChoice.Audio,
        onChoice = { onSelect(if (it == MediaChoice.Video) MediaType.Video else MediaType.Audio) },
        modifier = Modifier.fillMaxWidth(),
        disabledChoice = disabledChoice,
    )
}

@Composable
private fun VideoOptions(
    preview: PreviewState.Ready,
    onSelect: (Int) -> Unit,
) {
    val options = preview.media.options.video
    val current = options.getOrNull(preview.videoIndex) ?: return
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = DesignSize.TouchTarget),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        ) {
            Text(stringResource(R.string.download_quality), Modifier.weight(1f))
            Text(optionLabel(current, R.string.media_original))
            Icon(painterResource(R.drawable.ic_expand_more), contentDescription = null)
        }
        DropdownMenu(open, { open = false }) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(text = { Text(optionLabel(option, R.string.media_original)) }, onClick = {
                    onSelect(index)
                    open = false
                })
            }
        }
    }
}

@Composable
private fun optionLabel(
    option: MediaOption,
    fallback: Int,
): String {
    val context = LocalContext.current
    val quality =
        option.height?.let { formatVideoResolution(context, it) }
            ?: stringResource(fallback)
    val size =
        option.size?.let {
            val label = formatFileSize(context, it.bytes)
            if (it.estimated) stringResource(R.string.download_estimated_size, label) else label
        }
    val compatibility = if (option.merge == TrackMerge.WebM) stringResource(R.string.download_compatibility) else null
    val technical = listOfNotNull(quality, size).joinToString(stringResource(R.string.preview_metadata_separator))
    val locale = LocalConfiguration.current.locales[0]
    val label =
        if (option.height != null) {
            ltrToken(technical, locale)
        } else {
            technical
        }
    return listOfNotNull(label, compatibility).joinToString(stringResource(R.string.preview_metadata_separator))
}

private const val TYPE_TRANSITION_MILLIS = 200
