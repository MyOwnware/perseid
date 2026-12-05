package app.myownware.perseid.feature.update

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignMotion
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.PrimaryButton
import app.myownware.perseid.core.locale.ltrToken
import app.myownware.perseid.core.update.AppRelease
import app.myownware.perseid.core.update.AppUpdates
import java.io.IOException

/** Shows that a newer Perseid exists, with a direct APK download and a link to its release notes. */
@Composable
internal fun UpdateBanner(
    updates: AppUpdates,
    modifier: Modifier = Modifier,
) {
    val state by updates.state.collectAsState()
    val release = state.banner
    AnimatedVisibility(
        release != null,
        modifier,
        enter = fadeIn(tween(DesignMotion.STATE_MILLIS)) + expandVertically(tween(DesignMotion.STATE_MILLIS)),
        exit = fadeOut(tween(DesignMotion.SELECTION_MILLIS)) + shrinkVertically(tween(DesignMotion.STATE_MILLIS)),
    ) {
        if (release == null) return@AnimatedVisibility
        val colors = MaterialTheme.colorScheme
        Column(
            Modifier
                .fillMaxWidth()
                .padding(bottom = DesignSize.Section)
                .background(colors.surface, MaterialTheme.shapes.medium)
                .padding(start = DesignSize.Section, bottom = DesignSize.Small, end = DesignSize.Tiny),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_system_update), contentDescription = null)
                Text(
                    availableTitle(release),
                    Modifier.weight(1f).padding(start = DesignSize.RowGap),
                    style = MaterialTheme.typography.titleMedium,
                )
                IconButton(onClick = { updates.dismiss(release.version) }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.update_later))
                }
            }
            ReleaseActions(release)
        }
    }
}

@Composable
internal fun ReleaseActions(release: AppRelease) {
    val browser = LocalUriHandler.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(DesignSize.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PrimaryButton(stringResource(R.string.update_download), onClick = { browser.openUri(release.apk) })
        TextButton(
            onClick = { browser.openUri(release.page) },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        ) { Text(stringResource(R.string.update_notes)) }
    }
}

@Composable
private fun availableTitle(release: AppRelease): String {
    val locale = LocalConfiguration.current.locales[0]
    return stringResource(R.string.update_available, ltrToken(release.version, locale))
}

private sealed interface UpdateCheck {
    data object Checking : UpdateCheck

    data object UpToDate : UpdateCheck

    data object Failed : UpdateCheck

    data class Available(
        val release: AppRelease,
    ) : UpdateCheck
}

/** Checks GitHub while it is shown; leaving it cancels the request. */
@Composable
internal fun UpdateCheckContent(
    updates: AppUpdates,
    installed: String,
) {
    val check by produceState<UpdateCheck>(UpdateCheck.Checking, updates) {
        value =
            try {
                updates.check()?.let(UpdateCheck::Available) ?: UpdateCheck.UpToDate
            } catch (_: IOException) {
                UpdateCheck.Failed
            }
    }
    val locale = LocalConfiguration.current.locales[0]
    Column(verticalArrangement = Arrangement.spacedBy(DesignSize.Small)) {
        when (val result = check) {
            UpdateCheck.Checking -> {
                Text(stringResource(R.string.update_checking))
            }

            UpdateCheck.UpToDate -> {
                Text(stringResource(R.string.update_current, ltrToken(installed, locale)))
            }

            UpdateCheck.Failed -> {
                Text(stringResource(R.string.update_failed), color = MaterialTheme.colorScheme.error)
            }

            is UpdateCheck.Available -> {
                Text(availableTitle(result.release), style = MaterialTheme.typography.titleMedium)
                ReleaseActions(result.release)
            }
        }
    }
}
