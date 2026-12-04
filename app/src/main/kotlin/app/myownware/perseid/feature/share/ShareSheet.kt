package app.myownware.perseid.feature.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogWindowProvider
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.feature.download.DownloadViewModel
import app.myownware.perseid.feature.download.MediaPreviewCard
import app.myownware.perseid.feature.download.MediaSelection
import app.myownware.perseid.feature.download.PreviewContent
import app.myownware.perseid.feature.download.downloadAction
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShareSheet(
    model: DownloadViewModel,
    onClose: () -> Unit,
) {
    val state by model.state.collectAsState()
    val scope = rememberCoroutineScope()
    // The sheet closes only once the job is queued, so the share is never lost.
    val start =
        downloadAction {
            val queued = model.controls.start(model.state.value)
            scope.launch {
                queued?.join()
                onClose()
            }
        }
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        val sheetWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { sheetWindow?.isNavigationBarContrastEnforced = false }
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DesignSize.Gutter)
                .padding(bottom = DesignSize.Section)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(DesignSize.Section),
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
            PreviewContent(state.preview) { preview ->
                MediaPreviewCard(preview.media) { MediaSelection(preview, model, start) }
            }
        }
    }
}
