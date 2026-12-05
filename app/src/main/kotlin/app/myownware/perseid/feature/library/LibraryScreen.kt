package app.myownware.perseid.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignMotion
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.EmptyState
import app.myownware.perseid.core.design.SecondaryButton
import app.myownware.perseid.core.design.choiceChipColors
import app.myownware.perseid.core.design.downloadTitle
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.LibraryFolder
import app.myownware.perseid.core.download.launchSavedMedia
import app.myownware.perseid.feature.player.LocalPlayback
import app.myownware.perseid.feature.player.QueuedMedia
import kotlinx.coroutines.launch

@Composable
internal fun LibraryScreen(
    viewModel: LibraryViewModel,
    snackbars: SnackbarHostState,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsState()
    LifecycleResumeEffect(viewModel) {
        val refresh = scope.launch { viewModel.refresh() }
        onPauseOrDispose { refresh.cancel() }
    }
    BackHandler(state.openFolder != null) { viewModel.openFolder(null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(DesignSize.Small)) {
        val downloads = state.downloads
        when {
            downloads == null -> Unit
            downloads.isEmpty() && state.folders.isEmpty() -> LibraryEmpty(onDownload)
            else -> FolderTransition(state.openFolder) { LibraryResults(downloads, state, it, viewModel, snackbars) }
        }
    }
}

@Composable
private fun LibraryResults(
    downloads: List<DownloadJob>,
    state: LibraryUiState,
    open: LibraryFolder?,
    viewModel: LibraryViewModel,
    snackbars: SnackbarHostState,
) {
    var search by rememberSaveable(open?.id) { mutableStateOf("") }
    LibrarySearch(search, { search = it }, state.filter, viewModel::filter)
    val list = rememberLazyListState()
    val order = rememberLibraryOrder(list, viewModel::reorder)
    val stored = downloads.visibleIn(open, state.filter, search)
    LaunchedEffect(stored.map(DownloadJob::id)) { order.settle(stored.map(DownloadJob::id)) }
    val visible = order.arrange(stored)
    val reorderable = search.isBlank() && state.filter == LibraryFilter.All && visible.size > 1
    val folders = if (open == null && search.isBlank()) state.folders else emptyList()
    val queue = visible.map { QueuedMedia(it, downloadTitle(it)) }
    LazyColumn(state = list) {
        if (folders.isNotEmpty()) {
            item(key = "folders-title") { SectionTitle(R.string.library_section_folders, Modifier.animateItem()) }
        }
        items(folders.chunked(FOLDER_COLUMNS), key = { "folders-${it.first().id}" }) { pair ->
            Box(Modifier.animateItem().padding(bottom = DesignSize.Small)) {
                FolderCards(pair, downloads, viewModel::openFolder)
            }
        }
        if (folders.isNotEmpty() && visible.isNotEmpty()) {
            item(key = "files-title") { SectionTitle(R.string.library_section_files, Modifier.animateItem()) }
        }
        if (visible.isEmpty()) {
            val unfiltered = search.isBlank() && state.filter == LibraryFilter.All
            item { LibraryNothing(open != null, unfiltered, folders.isEmpty()) }
        }
        items(visible, key = DownloadJob::id, contentType = { FILE_CONTENT }) { item ->
            val dragging = order.dragged == item.id
            val place =
                if (dragging) {
                    Modifier
                        .zIndex(1f)
                        .graphicsLayer { translationY = order.draggedOffset }
                        .background(MaterialTheme.colorScheme.surface)
                } else {
                    Modifier.animateItem()
                }
            Column(place) {
                val handle: @Composable () -> Unit = { ReorderHandle(order, item.id) }
                LibraryItem(item, viewModel, snackbars, listing = LibraryListing(queue, handle.takeIf { reorderable }))
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun SectionTitle(
    text: Int,
    modifier: Modifier,
) {
    Text(
        stringResource(text),
        modifier.padding(top = DesignSize.Small, bottom = DesignSize.Small),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Slides a folder in from the end side when it opens, and back from the start side when it closes. */
@Composable
private fun FolderTransition(
    open: LibraryFolder?,
    content: @Composable (LibraryFolder?) -> Unit,
) {
    val end = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    AnimatedContent(
        open,
        transitionSpec = {
            val side = if (targetState != null) end else -end
            val slide = tween<IntOffset>(DesignMotion.STATE_MILLIS)
            (fadeIn(tween(DesignMotion.STATE_MILLIS)) + slideInHorizontally(slide) { side * it / SLIDE_FRACTION })
                .togetherWith(fadeOut(tween(DesignMotion.SELECTION_MILLIS)))
        },
        contentKey = { it?.id },
        label = "folder",
    ) { folder ->
        Column(verticalArrangement = Arrangement.spacedBy(DesignSize.Small)) { content(folder) }
    }
}

private const val SLIDE_FRACTION = 12

@Composable
private fun LibraryNothing(
    inFolder: Boolean,
    unfiltered: Boolean,
    noFolders: Boolean,
) {
    when {
        inFolder && unfiltered -> {
            EmptyState(
                stringResource(R.string.library_folder_empty_title),
                stringResource(R.string.library_folder_empty_description),
            )
        }

        unfiltered && !noFolders -> {
            Unit
        }

        else -> {
            EmptyState(
                stringResource(R.string.library_no_results),
                stringResource(R.string.library_no_results_description),
            )
        }
    }
}

/** The files a library row plays through, and its drag handle when the list can be reordered. */
internal class LibraryListing(
    val queue: List<QueuedMedia>,
    val handle: (@Composable () -> Unit)?,
)

internal class LibraryRowActions(
    val open: () -> Unit,
    val share: () -> Unit,
    val delete: () -> Unit,
    val move: () -> Unit,
)

@Composable
internal fun LibraryItem(
    item: DownloadJob,
    viewModel: LibraryViewModel,
    snackbars: SnackbarHostState,
    showSavedCheck: Boolean = false,
    listing: LibraryListing? = null,
) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    var moving by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val deleteFailure = stringResource(R.string.library_delete_failed)
    val openFailure = stringResource(R.string.download_open_failed)
    val playback = LocalPlayback.current
    val title = downloadTitle(item)
    val launch: (Boolean) -> Unit = { share ->
        val media = item.libraryMedia()
        if (media == null || !launchSavedMedia(context, media, share)) {
            scope.launch { snackbars.showSnackbar(openFailure) }
        }
    }
    val open = {
        if (playback == null) launch(false) else playback.play(listing?.queue ?: listOf(QueuedMedia(item, title)), item)
    }
    val actions = LibraryRowActions(open, { launch(true) }, { confirm = true }, { moving = true })
    LibraryRow(item, actions, showSavedCheck, listing?.handle)
    if (moving) MoveToFolder(item, viewModel) { moving = false }
    if (confirm) {
        ConfirmLibraryDelete(title, onCancel = { confirm = false }) {
            confirm = false
            scope.launch {
                if (!viewModel.delete(item)) snackbars.showSnackbar(deleteFailure)
            }
        }
    }
}

@Composable
private fun MoveToFolder(
    item: DownloadJob,
    viewModel: LibraryViewModel,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    var naming by rememberSaveable { mutableStateOf(false) }
    if (naming) {
        FolderNameDialog(state.folders, onClose) {
            onClose()
            viewModel.createFolder(it, moving = item)
        }
    } else {
        MoveToFolderSheet(item.folderId, state.folders, onClose, onNewFolder = { naming = true }) {
            onClose()
            viewModel.move(item, it)
        }
    }
}

@Composable
private fun LibrarySearch(
    search: String,
    onSearch: (String) -> Unit,
    filter: LibraryFilter,
    onFilter: (LibraryFilter) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        search,
        onSearch,
        Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.library_search)) },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.onSurface,
                focusedLabelColor = colors.onSurface,
            ),
    )
    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(DesignSize.Small)) {
        for (option in LibraryFilter.entries) {
            FilterChip(
                selected = filter == option,
                onClick = { onFilter(option) },
                label = { Text(stringResource(option.label)) },
                modifier = Modifier.heightIn(min = DesignSize.TouchTarget),
                colors = choiceChipColors(),
            )
        }
    }
}

@Composable
private fun ConfirmLibraryDelete(
    title: String,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = colors.surface,
        title = { Text(stringResource(R.string.library_delete_title)) },
        text = { Text(stringResource(R.string.library_delete_message, title)) },
        confirmButton = {
            TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = colors.error)) {
                Text(stringResource(R.string.library_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface)) {
                Text(stringResource(R.string.download_cancel_restart))
            }
        },
    )
}

@Composable
private fun LibraryEmpty(onDownload: () -> Unit) {
    EmptyState(
        title = stringResource(R.string.library_empty_title),
        description = stringResource(R.string.library_empty_description),
    ) {
        SecondaryButton(stringResource(R.string.library_open_download), onClick = onDownload)
    }
}
