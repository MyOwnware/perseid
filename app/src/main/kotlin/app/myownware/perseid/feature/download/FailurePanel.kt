package app.myownware.perseid.feature.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.feature.settings.message

internal data class HelpAction(
    val label: Int,
    val onClick: () -> Unit,
)

/** What a failure offers besides updating the engine: [main] is ignored while a site fix applies. */
internal data class FailureActions(
    val main: HelpAction? = null,
    val remove: HelpAction? = null,
    val enabled: Boolean = true,
)

private data class FailureView(
    val message: String,
    val busy: Boolean,
    val main: HelpAction?,
    val other: HelpAction?,
    val canReport: Boolean,
    val note: String? = null,
)

/** A failure's message, one main action, one other action and a menu to copy or report the details. */
@Composable
internal fun FailurePanel(
    failure: Failure,
    fix: EngineFix?,
    snackbars: SnackbarHostState,
    actions: FailureActions = FailureActions(),
    preview: Boolean = false,
) {
    val view = failureView(failure, stringResource(failure.message), fix, actions, preview)
    val enabled = actions.enabled
    val gap = if (preview) DesignSize.Small else 0.dp
    Column(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        if (view.main == null && view.other == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { FailureMessage(view, preview) }
                FailureMenu(failure, fix, snackbars, view.canReport, enabled)
            }
            return@Column
        }
        FailureMessage(view, preview)
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(DesignSize.Small),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                view.main?.let { MainButton(it, enabled, preview) }
                view.other?.let { OtherButton(it, enabled) }
            }
            FailureMenu(failure, fix, snackbars, view.canReport, enabled)
        }
    }
}

@Composable
private fun failureView(
    failure: Failure,
    message: String,
    fix: EngineFix?,
    actions: FailureActions,
    preview: Boolean,
): FailureView {
    val remove = actions.remove
    if (!failure.siteChanged || fix == null) return FailureView(message, false, actions.main, remove, true)
    val state by fix.state.collectAsState()
    var declined by rememberSaveable(failure.target.toString()) { mutableStateOf(false) }
    val updateLabel = if (preview) R.string.fix_update else R.string.fix_update_short
    val update = HelpAction(updateLabel) { fix.update(failure.target) }
    val other = remove ?: HelpAction(R.string.fix_not_now) { declined = true }.takeUnless { declined }
    val report = reportAction(failure, fix)
    return when {
        !state.about(failure.target) -> FailureView(message, false, update.takeUnless { declined }, other, true)
        state.status == FixStatus.Updating -> busyView(R.string.engine_updating, remove)
        state.status == FixStatus.Waiting -> busyView(R.string.engine_waiting, remove)
        state.status == FixStatus.UpToDate -> upToDateView(report, remove)
        else -> FailureView(stringResource(state.problem.message()), false, update, other, true)
    }
}

// Report becomes the main action here, so the menu does not repeat it.
@Composable
private fun upToDateView(
    report: HelpAction,
    remove: HelpAction?,
) = FailureView(
    stringResource(R.string.fix_site_broken),
    false,
    report,
    remove,
    false,
    stringResource(R.string.fix_up_to_date),
)

@Composable
private fun busyView(
    message: Int,
    remove: HelpAction?,
) = FailureView(stringResource(message), true, null, remove, true)

@Composable
private fun FailureMessage(
    view: FailureView,
    preview: Boolean,
) {
    val style = if (preview) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodySmall
    if (!view.busy) {
        Text(view.message, style = style, color = MaterialTheme.colorScheme.error)
        view.note?.let { Text(it, style = style) }
        return
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(DesignSize.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            Modifier.size(DesignSize.Icon),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            strokeWidth = 2.dp,
        )
        Text(view.message, style = style)
    }
}

@Composable
private fun MainButton(
    action: HelpAction,
    enabled: Boolean,
    preview: Boolean,
) {
    // Amber is kept for the preview and the Download button; rows use a quieter neutral fill.
    val colors = MaterialTheme.colorScheme
    val rowColors = ButtonDefaults.buttonColors(colors.onSurface.copy(alpha = ROW_FILL_ALPHA), colors.onSurface)
    Button(
        onClick = action.onClick,
        enabled = enabled,
        modifier = if (preview) Modifier else Modifier.height(ROW_BUTTON_HEIGHT),
        shape = MaterialTheme.shapes.small,
        colors = if (preview) ButtonDefaults.buttonColors() else rowColors,
        contentPadding = PaddingValues(horizontal = DesignSize.Gutter),
    ) { Text(stringResource(action.label)) }
}

private val ROW_BUTTON_HEIGHT = 36.dp
private const val ROW_FILL_ALPHA = 0.08f

@Composable
private fun OtherButton(
    action: HelpAction,
    enabled: Boolean,
) {
    val colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
    TextButton(onClick = action.onClick, enabled = enabled, colors = colors) { Text(stringResource(action.label)) }
}
