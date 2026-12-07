package app.myownware.perseid.feature.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import app.myownware.perseid.core.download.message
import app.myownware.perseid.core.download.requiresRestart

@Composable
internal fun AttentionDownload(
    job: DownloadJob,
    removing: Boolean,
    controls: DownloadControls,
    fix: EngineFix?,
    snackbars: SnackbarHostState,
) {
    val restart = job.requiresRestart
    val action =
        when {
            job.state == JobState.AndroidPaused -> R.string.download_resume_short
            restart -> R.string.download_start_again
            else -> R.string.preview_try_again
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
            FailurePanel(
                job.failure().let { if (removing) it.copy(message = R.string.download_cancelling) else it },
                fix,
                snackbars,
                FailureActions(
                    main = HelpAction(action) { controls.resume(job, restart) },
                    remove = HelpAction(R.string.download_remove) { controls.requestCancel(job) },
                    enabled = !removing,
                ),
            )
        }
    }
}

internal data class Failure(
    val target: FixTarget,
    val type: String,
    val url: String,
    val detail: String?,
    val siteChanged: Boolean,
    val message: Int,
)

internal fun DownloadJob.failure(): Failure {
    val type = if (state == JobState.AndroidPaused) "AndroidStopped" else error?.name ?: "Unknown"
    return Failure(FixTarget.Download(id), type, url, errorDetail, error == DownloadError.SiteChanged, message())
}

private fun DownloadJob.message(): Int =
    when {
        error == DownloadError.CouldNotStart -> R.string.download_start_failed
        state == JobState.AndroidPaused -> R.string.download_android_attention
        requiresRestart -> R.string.download_resume_blocked
        else -> error.message()
    }
