package app.myownware.perseid.feature.download

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.myownware.perseid.BuildConfig
import app.myownware.perseid.R
import app.myownware.perseid.core.report.ErrorReport
import app.myownware.perseid.core.report.siteOf
import kotlinx.coroutines.launch

@Composable
internal fun FailureMenu(
    failure: Failure,
    fix: EngineFix?,
    snackbars: SnackbarHostState,
    canReport: Boolean,
    enabled: Boolean,
) {
    var open by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copied = stringResource(R.string.error_details_copied)
    val report = reportAction(failure, fix)
    Box {
        IconButton(onClick = { open = true }, enabled = enabled) {
            Icon(
                painterResource(R.drawable.ic_more_vert),
                stringResource(R.string.failure_options),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.copy_error_details)) }, onClick = {
                open = false
                scope.launch {
                    copyText(context, errorReport(failure, fix).text())
                    // Android 13 and later confirm copies themselves.
                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) snackbars.showSnackbar(copied)
                }
            })
            if (canReport) {
                DropdownMenuItem(text = { Text(stringResource(report.label)) }, onClick = {
                    open = false
                    report.onClick()
                })
            }
        }
    }
}

@Composable
internal fun reportAction(
    failure: Failure,
    fix: EngineFix?,
): HelpAction {
    val browser = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    return HelpAction(R.string.fix_report) { scope.launch { browser.openUri(errorReport(failure, fix).issueUrl()) } }
}

private suspend fun errorReport(
    failure: Failure,
    fix: EngineFix?,
) = ErrorReport(
    site = siteOf(failure.url),
    type = failure.type,
    detail = failure.detail,
    appVersion = BuildConfig.VERSION_NAME,
    engineVersion = fix?.engineVersion() ?: BuildConfig.BUNDLED_YT_DLP_VERSION,
    androidVersion = Build.VERSION.RELEASE,
    device = "${Build.MANUFACTURER} ${Build.MODEL}",
)

private fun copyText(
    context: Context,
    text: String,
) {
    val clip = ClipData.newPlainText(context.getString(R.string.copy_error_details), text)
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
}
