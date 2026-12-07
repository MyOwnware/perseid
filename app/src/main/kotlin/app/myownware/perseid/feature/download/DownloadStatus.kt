package app.myownware.perseid.feature.download

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignMotion
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.DownloadRow
import app.myownware.perseid.core.design.DownloadRowContent
import app.myownware.perseid.core.design.TransferState
import app.myownware.perseid.core.design.downloadTitle
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.JobState
import app.myownware.perseid.core.download.MAX_PERCENT
import app.myownware.perseid.core.locale.TransferMetrics
import app.myownware.perseid.feature.library.LibraryItem
import app.myownware.perseid.feature.library.LibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The rows of the queue, remembered so a row that leaves can fade out before it is dropped. */
internal class QueueRows(
    val active: SectionRows,
    val attention: SectionRows,
    val pendingCancel: String?,
)

@Composable
internal fun rememberQueueRows(
    jobs: List<DownloadJob>,
    controls: DownloadControls,
    snackbars: SnackbarHostState,
): QueueRows {
    val pending by controls.pending.collectAsState()
    CancellationSnackbar(pending, controls, snackbars)
    val active = jobs.filter { it.state !in AttentionStates && it.state != JobState.Saved }
    val attention = jobs.filter { it.state in AttentionStates }
    return QueueRows(rememberSectionRows(active), rememberSectionRows(attention), pending)
}

internal fun LazyListScope.downloadStatus(
    queue: QueueRows,
    controls: DownloadControls,
    fix: EngineFix?,
    snackbars: SnackbarHostState,
) {
    section(R.string.download_in_progress, queue.active) { job ->
        ActiveDownload(job, queue.pendingCancel == job.id, controls)
    }
    section(R.string.download_needs_attention, queue.attention) { job ->
        AttentionDownload(job, queue.pendingCancel == job.id, controls, fix, snackbars)
    }
}

internal class RecentRows(
    val rows: SectionRows,
    val freshId: String?,
)

@Composable
internal fun rememberRecentRows(jobs: List<DownloadJob>): RecentRows {
    val newest = jobs.firstOrNull()
    val fresh by produceState(false, newest?.id) {
        val finished = newest?.finishedAt ?: return@produceState
        val remaining = finished + SAVED_CONFIRMATION_MILLIS - System.currentTimeMillis()
        if (remaining <= 0) return@produceState
        value = true
        delay(remaining)
        value = false
    }
    return RecentRows(rememberSectionRows(jobs), newest?.id?.takeIf { fresh })
}

internal fun LazyListScope.recentlySaved(
    recent: RecentRows,
    library: () -> LibraryViewModel,
    snackbars: SnackbarHostState,
    onLibrary: () -> Unit,
) {
    section(R.string.download_recent, recent.rows, onLibrary) { job ->
        LibraryItem(job, library(), snackbars, showSavedCheck = job.id == recent.freshId)
    }
}

@Composable
private fun CancellationSnackbar(
    pending: String?,
    controls: DownloadControls,
    snackbars: SnackbarHostState,
) {
    val message = stringResource(R.string.download_cancelling)
    val undo = stringResource(R.string.download_undo)
    LaunchedEffect(pending) {
        if (pending != null) {
            val result = snackbars.showSnackbar(message, undo, duration = SnackbarDuration.Indefinite)
            if (result == SnackbarResult.ActionPerformed) controls.undoCancel()
        }
    }
}

@Composable
internal fun recentDownloads(jobs: List<DownloadJob>): List<DownloadJob> {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val recent =
        jobs
            .filter { it.state == JobState.Saved && (it.finishedAt ?: 0) > now - RECENT_MILLIS }
            .sortedByDescending(DownloadJob::finishedAt)
            .take(RECENT_LIMIT)
    LaunchedEffect(recent) {
        val expires = recent.lastOrNull()?.finishedAt?.plus(RECENT_MILLIS) ?: return@LaunchedEffect
        delay((expires - System.currentTimeMillis()).coerceAtLeast(0))
        now = System.currentTimeMillis()
    }
    return recent
}

@Composable
private fun ActiveDownload(
    job: DownloadJob,
    cancelling: Boolean,
    controls: DownloadControls,
) {
    val metrics = job.speed?.let { speed -> job.eta?.let { TransferMetrics(speed, it) } }
    val status = if (cancelling) TransferState.Cancelling else job.state.transferState()
    DownloadRow(
        content =
            DownloadRowContent(
                downloadTitle(job),
                status,
                job.progress.toFloat() / MAX_PERCENT,
                metrics,
                jobThumbnail(job.thumbnailPath),
                toggleEnabled = !cancelling && job.state in ToggleStates,
                cancelEnabled = job.canCancel && !cancelling,
            ),
        onToggle = {
            if (job.state == JobState.Paused) controls.resume(job) else controls.pause(job)
        },
        onCancel = { controls.requestCancel(job) },
    )
}

@Composable
internal fun jobThumbnail(path: String?): BitmapPainter? {
    val bitmap by produceState<Bitmap?>(null, path) {
        value = withContext(Dispatchers.IO) { path?.let(BitmapFactory::decodeFile) }
    }
    return remember(bitmap) { bitmap?.let { BitmapPainter(it.asImageBitmap()) } }
}

private fun JobState.transferState(): TransferState =
    when (this) {
        JobState.Downloading -> TransferState.Downloading
        JobState.Merging -> TransferState.Merging
        JobState.Publishing -> TransferState.Publishing
        JobState.Paused -> TransferState.Paused
        JobState.Waiting -> TransferState.Waiting
        JobState.AndroidPaused -> TransferState.AndroidPaused
        JobState.Pausing -> TransferState.Pausing
        JobState.Retrying -> TransferState.Retrying
        JobState.Cancelling -> TransferState.Cancelling
        else -> TransferState.Queued
    }

private val ToggleStates =
    setOf(JobState.Downloading, JobState.Merging, JobState.Paused, JobState.Waiting, JobState.Retrying)

private val AttentionStates = setOf(JobState.Failed, JobState.AndroidPaused)
private const val SAVED_CONFIRMATION_MILLIS = 5_000L
private const val RECENT_LIMIT = 3
private const val RECENT_MILLIS = 24 * 60 * 60 * 1000L
