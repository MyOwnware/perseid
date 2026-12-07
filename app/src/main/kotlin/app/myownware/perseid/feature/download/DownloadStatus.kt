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
import androidx.compose.runtime.key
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

@Composable
internal fun DownloadStatus(
    jobs: List<DownloadJob>,
    controls: DownloadControls,
    fix: EngineFix?,
    snackbars: SnackbarHostState,
    savedSection: @Composable () -> Unit,
) {
    val pending by controls.pending.collectAsState()
    CancellationSnackbar(pending, controls, snackbars)
    val active = jobs.filter { it.state !in AttentionStates && it.state != JobState.Saved }
    val attention = jobs.filter { it.state in AttentionStates }
    DownloadSection(R.string.download_in_progress, active) { job ->
        ActiveDownload(job, pending == job.id, controls)
    }
    DownloadSection(R.string.download_needs_attention, attention) { job ->
        AttentionDownload(job, pending == job.id, controls, fix, snackbars)
    }
    savedSection()
}

@Composable
internal fun RecentlySaved(
    jobs: List<DownloadJob>,
    library: () -> LibraryViewModel,
    snackbars: SnackbarHostState,
    onLibrary: () -> Unit,
) {
    val newest = jobs.firstOrNull()
    val fresh by produceState(false, newest?.id) {
        val finished = newest?.finishedAt ?: return@produceState
        val remaining = finished + SAVED_CONFIRMATION_MILLIS - System.currentTimeMillis()
        if (remaining <= 0) return@produceState
        value = true
        delay(remaining)
        value = false
    }
    DownloadSection(R.string.download_recent, jobs, onLibrary) { job ->
        LibraryItem(job, library(), snackbars, showSavedCheck = fresh && job.id == newest?.id)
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
private fun DownloadSection(
    title: Int,
    jobs: List<DownloadJob>,
    onSeeAll: (() -> Unit)? = null,
    content: @Composable (DownloadJob) -> Unit,
) {
    val rows = remember { mutableStateOf(jobs) }
    val live = jobs.associateBy(DownloadJob::id)
    val outgoing = rows.value.filter { it.id !in live }
    LaunchedEffect(jobs) { rows.value = jobs + outgoing }
    if (jobs.isEmpty() && outgoing.isEmpty()) return
    Column {
        if (jobs.isNotEmpty()) SectionHeader(title, jobs.size, onSeeAll)
        for (job in jobs + outgoing) {
            key(job.id) {
                val visible = remember { MutableTransitionState(false) }
                visible.targetState = job.id in live
                LaunchedEffect(visible.isIdle, visible.currentState) {
                    if (visible.isIdle && !visible.currentState && !visible.targetState) {
                        rows.value = rows.value.filterNot { it.id == job.id }
                    }
                }
                AnimatedVisibility(
                    visible,
                    enter = fadeIn(tween(DesignMotion.STATE_MILLIS)),
                    exit = fadeOut(tween(DesignMotion.STATE_MILLIS)),
                ) {
                    Column {
                        HorizontalDivider()
                        content(job)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: Int,
    count: Int,
    onSeeAll: (() -> Unit)?,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.download_section_label, stringResource(title), count.toString()),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
        )
        if (onSeeAll != null) {
            TextButton(
                onClick = onSeeAll,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            ) { Text(stringResource(R.string.download_see_all)) }
        }
    }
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
