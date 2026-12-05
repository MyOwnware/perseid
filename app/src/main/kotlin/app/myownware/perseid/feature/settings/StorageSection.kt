package app.myownware.perseid.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.SecondaryButton
import app.myownware.perseid.core.locale.formatFileSize
import app.myownware.perseid.core.locale.ltrToken

@Composable
internal fun StorageSection(storage: StorageViewModel) {
    val state by storage.state.collectAsState()
    var confirm by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(storage) {
        storage.refresh()
        onPauseOrDispose {}
    }
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val bytes = state.bytes
    SettingsSection(stringResource(R.string.settings_storage)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = DesignSize.TouchTarget).padding(vertical = DesignSize.Tiny),
            horizontalArrangement = Arrangement.spacedBy(DesignSize.RowGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_sd_storage), contentDescription = null, tint = colors.onSurfaceVariant)
            Text(stringResource(R.string.settings_storage_media), Modifier.weight(1f))
            Text(
                bytes?.let { ltrToken(formatFileSize(context, it), locale) }
                    ?: stringResource(R.string.settings_storage_unknown),
                color = colors.onSurfaceVariant,
            )
            if (bytes != null && bytes > 0) {
                TextButton(
                    onClick = { confirm = true },
                    enabled = !state.clearing,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                ) { Text(stringResource(R.string.settings_storage_clear)) }
            }
        }
        if (state.failed) {
            Text(
                stringResource(R.string.settings_storage_error),
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
            )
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
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_storage_confirm)) },
        text = { Text(stringResource(R.string.settings_storage_confirm_message)) },
        confirmButton = {
            TextButton(onClick = onClear, colors = ButtonDefaults.textButtonColors(contentColor = colors.error)) {
                Text(stringResource(R.string.library_delete))
            }
        },
        dismissButton = { SecondaryButton(stringResource(R.string.download_cancel_restart), onClick = onDismiss) },
        containerColor = colors.surface,
    )
}
