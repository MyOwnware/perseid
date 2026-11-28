package app.myownware.perseid.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.SecondaryButton
import app.myownware.perseid.core.download.DOWNLOAD_PATH
import app.myownware.perseid.core.download.StorageUsage
import app.myownware.perseid.core.locale.formatFileSize

@Composable
internal fun StorageSection(storage: StorageViewModel) {
    val state by storage.state.collectAsState()
    var confirm by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(storage) {
        storage.refresh()
        onPauseOrDispose {}
    }
    SettingsSection(stringResource(R.string.settings_storage)) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = DesignSize.Small),
            verticalArrangement = Arrangement.spacedBy(DesignSize.Small),
        ) {
            Text(stringResource(R.string.settings_storage_path, DOWNLOAD_PATH.trimEnd('/')))
            state.usage?.let { StorageBreakdown(it) }
            val size = state.usage?.clearable?.let { formatFileSize(LocalContext.current, it) }
            val displaySize = size ?: stringResource(R.string.settings_storage_unknown)
            Text(stringResource(R.string.settings_storage_unfinished, displaySize))
            SecondaryButton(
                stringResource(R.string.settings_storage_clear),
                enabled = (state.usage?.clearable ?: 0) > 0 && !state.clearing,
                onClick = { confirm = true },
            )
            if (state.failed) {
                Text(stringResource(R.string.settings_storage_error), color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (confirm) {
        ClearStorageDialog({ confirm = false }) {
            confirm = false
            storage.clear()
        }
    }
}

@Composable
private fun ClearStorageDialog(
    onDismiss: () -> Unit,
    onClear: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_storage_confirm)) },
        text = { Text(stringResource(R.string.settings_storage_confirm_message)) },
        confirmButton = { SecondaryButton(stringResource(R.string.settings_storage_clear), onClick = onClear) },
        dismissButton = { SecondaryButton(stringResource(R.string.download_cancel_restart), onClick = onDismiss) },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
private fun StorageBreakdown(usage: StorageUsage) {
    val context = LocalContext.current
    Text(stringResource(R.string.settings_storage_total, formatFileSize(context, usage.total)))
    val entries =
        listOf(
            R.string.settings_storage_app to usage.app,
            R.string.settings_storage_engine to usage.engine,
            R.string.settings_storage_previous_engine to usage.previousEngine,
            R.string.settings_storage_partials to usage.partials,
            R.string.settings_storage_cache to usage.cache,
            R.string.settings_storage_database to usage.database,
            R.string.settings_storage_other to usage.other,
        )
    for ((label, bytes) in entries) {
        Text(stringResource(label, formatFileSize(context, bytes)), style = MaterialTheme.typography.bodySmall)
    }
}
