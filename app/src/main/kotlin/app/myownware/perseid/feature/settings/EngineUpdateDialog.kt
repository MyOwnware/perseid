package app.myownware.perseid.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.SecondaryButton
import app.myownware.perseid.core.engine.EngineProblem

@Composable
internal fun EngineUpdateDialog(
    model: EngineUpdateViewModel,
    state: EngineUpdateState,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.settings_engine_update)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(DesignSize.Small)) {
                EngineVersions(state)
                state.message()?.let { Text(state.messageText(it), Modifier.padding(top = DesignSize.Small)) }
                state.other?.takeUnless { state.busy }?.let { version ->
                    val label = if (state.otherIsNewer) R.string.engine_use_again else R.string.engine_go_back
                    SecondaryButton(stringResource(label, version), onClick = model::restore)
                }
            }
        },
        confirmButton = { EngineUpdateAction(model, state) },
        dismissButton = { SecondaryButton(stringResource(R.string.settings_close), onClick = onClose) },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
private fun EngineVersions(state: EngineUpdateState) {
    VersionRow(R.string.engine_in_use, state.installed)
    state.available
        ?.takeIf { state.status == EngineStatus.Available && !state.availableOnPhone }
        ?.let { VersionRow(R.string.engine_available_label, it) }
    state.other?.let { VersionRow(R.string.engine_on_phone, it) }
}

@Composable
private fun VersionRow(
    label: Int,
    version: String,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DesignSize.RowGap)) {
        Text(
            stringResource(label),
            Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(version, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun EngineUpdateState.messageText(message: Int): String {
    val restored = message == R.string.engine_restored
    return if (restored) stringResource(message, installed) else stringResource(message)
}

@Composable
private fun EngineUpdateAction(
    model: EngineUpdateViewModel,
    state: EngineUpdateState,
) {
    if (state.status == EngineStatus.Available && !state.availableOnPhone) {
        SecondaryButton(stringResource(R.string.engine_confirm), onClick = model::confirm)
    } else if (state.status in setOf(EngineStatus.Idle, EngineStatus.Failed, EngineStatus.Restored)) {
        SecondaryButton(stringResource(R.string.engine_check), onClick = model::check)
    }
}

private fun EngineUpdateState.message(): Int? =
    when (status) {
        EngineStatus.Idle -> null
        EngineStatus.Checking -> R.string.engine_checking
        EngineStatus.Available -> if (availableOnPhone) R.string.engine_available_stored else R.string.engine_available
        EngineStatus.UpToDate -> R.string.engine_up_to_date
        EngineStatus.Updating -> R.string.engine_updating
        EngineStatus.Waiting -> R.string.engine_waiting
        EngineStatus.Updated -> R.string.engine_updated
        EngineStatus.Restored -> R.string.engine_restored
        EngineStatus.Failed -> problem.message()
    }

internal fun EngineProblem?.message(): Int =
    when (this) {
        EngineProblem.Offline -> R.string.engine_offline
        EngineProblem.Signature -> R.string.engine_signature_failed
        EngineProblem.Checksum -> R.string.engine_checksum_failed
        EngineProblem.Version -> R.string.engine_version_failed
        EngineProblem.Startup -> R.string.engine_startup_failed
        EngineProblem.Storage -> R.string.engine_storage_failed
        else -> R.string.engine_network_failed
    }
