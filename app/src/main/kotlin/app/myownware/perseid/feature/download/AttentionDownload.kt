package app.myownware.perseid.feature.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.DownloadThumbnail
import app.myownware.perseid.core.design.downloadTitle
import app.myownware.perseid.core.download.DownloadError
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.download.requiresRestart

@Composable
internal fun AttentionDownload(
    job: DownloadJob,
    removing: Boolean,
    controls: DownloadControls,
) {
    val restart = job.requiresRestart
    val message =
        when {
            removing -> R.string.download_cancelling
            job.error == DownloadError.CouldNotStart -> R.string.download_start_failed
            job.state == JobState.AndroidPaused -> R.string.download_android_attention
            restart -> R.string.download_resume_blocked
            else -> job.error.message()
        }
    Row(
        Modifier.fillMaxWidth().padding(top = DesignSize.Small),
        horizontalArrangement = Arrangement.spacedBy(DesignSize.Small),
    ) {
        DownloadThumbnail(jobThumbnail(job.thumbnailPath))
        Column(Modifier.weight(1f)) {
            Text(
                downloadTitle(job),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            AttentionActions(job, restart, removing, controls)
        }
    }
}

@Composable
private fun AttentionActions(
    job: DownloadJob,
    restart: Boolean,
    removing: Boolean,
    controls: DownloadControls,
) {
    val action =
        when {
            job.state == JobState.AndroidPaused -> R.string.download_resume_action
            restart -> R.string.download_start_again
            else -> R.string.preview_try_again
        }
    val colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
    FlowRow(verticalArrangement = Arrangement.Center, horizontalArrangement = Arrangement.spacedBy(DesignSize.Tiny)) {
        TextButton(onClick = { controls.resume(job, restart) }, enabled = !removing, colors = colors) {
            Text(stringResource(action))
        }
        TextButton(onClick = { controls.requestCancel(job) }, enabled = !removing, colors = colors) {
            Text(stringResource(R.string.download_remove))
        }
    }
}

private fun DownloadError?.message(): Int =
    when (this) {
        DownloadError.CannotResume -> R.string.download_resume_blocked
        DownloadError.NoSpace -> R.string.download_no_space
        DownloadError.Offline -> R.string.download_offline
        DownloadError.Refused, DownloadError.Expired -> R.string.download_refused
        DownloadError.Merge -> R.string.download_merge_failed
        DownloadError.Save -> R.string.download_save_failed
        else -> R.string.download_failed
    }
