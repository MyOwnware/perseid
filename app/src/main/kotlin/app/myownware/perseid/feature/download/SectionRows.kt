package app.myownware.perseid.feature.download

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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignMotion
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.download.DownloadJob

internal class SectionRows(
    val jobs: List<DownloadJob>,
    val shown: List<DownloadJob>,
    val drop: (String) -> Unit,
) {
    private val live = jobs.mapTo(HashSet()) { it.id }

    fun isLive(job: DownloadJob) = job.id in live
}

@Composable
internal fun rememberSectionRows(jobs: List<DownloadJob>): SectionRows {
    val rows = remember { mutableStateOf(jobs) }
    val live = jobs.mapTo(HashSet()) { it.id }
    val outgoing = rows.value.filter { it.id !in live }
    LaunchedEffect(jobs) { rows.value = jobs + outgoing }
    return SectionRows(jobs, jobs + outgoing) { id -> rows.value = rows.value.filterNot { it.id == id } }
}

internal fun LazyListScope.section(
    title: Int,
    rows: SectionRows,
    onSeeAll: (() -> Unit)? = null,
    content: @Composable (DownloadJob) -> Unit,
) {
    if (rows.jobs.isNotEmpty()) {
        item(key = "section-$title", contentType = "section") { SectionHeader(title, rows.jobs.size, onSeeAll) }
    }
    // A job can sit in two sections while it fades out of one, so keys carry the section.
    items(rows.shown, key = { "$title-${it.id}" }, contentType = { "job" }) { job ->
        FadingRow(rows.isLive(job), { rows.drop(job.id) }) { content(job) }
    }
}

@Composable
private fun FadingRow(
    live: Boolean,
    onGone: () -> Unit,
    content: @Composable () -> Unit,
) {
    val visible = remember { MutableTransitionState(false) }
    visible.targetState = live
    LaunchedEffect(visible.isIdle, visible.currentState) {
        if (visible.isIdle && !visible.currentState && !visible.targetState) onGone()
    }
    AnimatedVisibility(
        visible,
        enter = fadeIn(tween(DesignMotion.STATE_MILLIS)),
        exit = fadeOut(tween(DesignMotion.STATE_MILLIS)),
    ) {
        Column {
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun SectionHeader(
    title: Int,
    count: Int,
    onSeeAll: (() -> Unit)?,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = DesignSize.Section),
    ) {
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
