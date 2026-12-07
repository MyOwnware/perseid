package app.myownware.perseid.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.myownware.perseid.R
import app.myownware.perseid.core.preferences.ShareChoice

@Composable
internal fun ShareChoiceDialog(
    title: String,
    selected: ShareChoice,
    onSelect: (ShareChoice) -> Unit,
    onClose: () -> Unit,
) {
    OptionsDialog(title, ShareChoice.entries.map { it to shareLabel(it) }, selected, onClose) {
        onSelect(it)
        onClose()
    }
}

@Composable
internal fun shareLabel(choice: ShareChoice): String =
    stringResource(
        when (choice) {
            ShareChoice.Ask -> R.string.settings_share_ask
            ShareChoice.DownloadNow -> R.string.share_download_now
            ShareChoice.ChooseOptions -> R.string.share_choose_options
        },
    )
