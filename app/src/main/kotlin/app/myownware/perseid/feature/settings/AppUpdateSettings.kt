package app.myownware.perseid.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.myownware.perseid.BuildConfig
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.update.AppUpdates
import app.myownware.perseid.feature.update.UpdateCheckContent

@Composable
internal fun AppUpdateSettings(updates: AppUpdates) {
    val state by updates.state.collectAsState()
    var checking by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.settings_app_update)
    SettingRow(title, settingVersion(BuildConfig.VERSION_NAME), R.drawable.ic_system_update) { checking = true }
    SwitchRow(
        stringResource(R.string.settings_app_update_auto),
        stringResource(R.string.settings_app_update_auto_hint),
        state.automatic,
        updates::setAutomatic,
    )
    if (checking) {
        SettingsDialog(title, { checking = false }) { UpdateCheckContent(updates, BuildConfig.VERSION_NAME) }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    hint: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = DesignSize.TouchTarget)
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(start = DesignSize.Icon + DesignSize.RowGap, bottom = DesignSize.Small),
        horizontalArrangement = Arrangement.spacedBy(DesignSize.RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Switch(
            checked,
            onCheckedChange = null,
            colors =
                SwitchDefaults.colors(
                    checkedTrackColor = colors.primary,
                    checkedThumbColor = colors.onPrimary,
                ),
        )
    }
}
