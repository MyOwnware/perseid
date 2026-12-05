package app.myownware.perseid.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.text.BidiFormatter
import androidx.core.text.TextDirectionHeuristicsCompat
import app.myownware.perseid.BuildConfig
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.SecondaryButton

@Composable
internal fun PrivacyDialog(onClose: () -> Unit) {
    SettingsDialog(stringResource(R.string.settings_privacy), onClose) {
        Column(
            Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(DesignSize.Small),
        ) {
            Text(stringResource(R.string.settings_privacy_summary))
            Text(stringResource(R.string.settings_privacy_storage))
            Text(stringResource(R.string.settings_privacy_network))
        }
    }
}

@Composable
internal fun AboutDialog(
    engineVersion: String,
    onClose: () -> Unit,
) {
    val browser = LocalUriHandler.current
    SettingsDialog(stringResource(R.string.settings_about), onClose) {
        Column(
            Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(DesignSize.Small),
        ) {
            Text(stringResource(R.string.settings_version, settingVersion(BuildConfig.VERSION_NAME)))
            Text(stringResource(R.string.engine_installed, settingVersion(engineVersion)))
            Text(stringResource(R.string.settings_about_license))
            SecondaryButton(stringResource(R.string.settings_about_source), onClick = { browser.openUri(REPOSITORY) })
            SecondaryButton(stringResource(R.string.settings_about_issue), onClick = {
                browser.openUri("$REPOSITORY/issues")
            })
            SettingsCredit()
        }
    }
}

private const val REPOSITORY = "https://github.com/MyOwnware/perseid"

@Composable
internal fun settingVersion(version: String): String =
    BidiFormatter
        .getInstance(LocalConfiguration.current.locales[0])
        .unicodeWrap(version, TextDirectionHeuristicsCompat.LTR)

@Composable
internal fun SettingsCredit() {
    Text(
        stringResource(R.string.settings_credit),
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
internal fun SettingsFooter(onLicenses: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var bursts by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val strip = Modifier.fillMaxWidth().height(METEOR_HEIGHT).clipToBounds()
        MeteorShower(bursts, colors.onSurfaceVariant, colors.primary, strip)
        Icon(
            painterResource(R.drawable.perseid_mark_monochrome),
            contentDescription = stringResource(R.string.settings_meteor),
            modifier = Modifier.size(MARK_SIZE).clickable(role = Role.Button) { bursts++ },
            tint = colors.onSurface,
        )
        Text(
            stringResource(R.string.settings_version, settingVersion(BuildConfig.VERSION_NAME)),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        SettingsCredit()
        val linkColors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)
        TextButton(onClick = onLicenses, colors = linkColors) {
            Text(stringResource(R.string.settings_licenses_link))
        }
    }
}

private val METEOR_HEIGHT = 72.dp
private val MARK_SIZE = 72.dp
