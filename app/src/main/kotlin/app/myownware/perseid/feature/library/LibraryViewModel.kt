package app.myownware.perseid.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.myownware.perseid.R
import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.LibraryFolder
import app.myownware.perseid.core.engine.MediaType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class LibraryViewModel(
    private val library: LibraryFiles,
    private val folderStore: LibraryFolders,
) : ViewModel() {
    private val filter = MutableStateFlow(LibraryFilter.All)
    private val checked = MutableStateFlow(false)
    private val openFolderId = MutableStateFlow<Long?>(null)
    private val folderView =
        combine(folderStore.folders, openFolderId) { folders, id -> folders to folders.firstOrNull { it.id == id } }
    val state =
        combine(library.items, filter, checked, folderView) { items, choice, ready, (folders, open) ->
            LibraryUiState(items.takeIf { ready }, choice, folders, open)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), LibraryUiState())

    fun filter(choice: LibraryFilter) {
        filter.value = choice
    }

    suspend fun refresh() {
        library.reconcile()
        checked.value = true
    }

    suspend fun delete(item: DownloadJob): Boolean = library.delete(item)

    fun openFolder(folder: LibraryFolder?) {
        openFolderId.value = folder?.id
    }

    fun createFolder(
        name: String,
        moving: DownloadJob? = null,
    ) {
        viewModelScope.launch {
            val id = folderStore.create(name)
            moving?.let { folderStore.move(it, id) }
        }
    }

    fun renameFolder(
        folder: LibraryFolder,
        name: String,
    ) {
        viewModelScope.launch { folderStore.rename(folder, name) }
    }

    fun deleteFolder(folder: LibraryFolder) {
        if (openFolderId.value == folder.id) openFolderId.value = null
        viewModelScope.launch { folderStore.delete(folder) }
    }

    fun move(
        item: DownloadJob,
        folder: LibraryFolder?,
    ) {
        viewModelScope.launch { folderStore.move(item, folder?.id) }
    }

    fun reorder(ids: List<String>) {
        viewModelScope.launch { folderStore.reorder(ids) }
    }
}

internal data class LibraryUiState(
    val downloads: List<DownloadJob>? = null,
    val filter: LibraryFilter = LibraryFilter.All,
    val folders: List<LibraryFolder> = emptyList(),
    val openFolder: LibraryFolder? = null,
)

internal enum class LibraryFilter(
    val label: Int,
    val type: MediaType?,
) {
    All(R.string.library_all, null),
    Video(R.string.media_video, MediaType.Video),
    Audio(R.string.media_audio, MediaType.Audio),
}

internal fun List<DownloadJob>.matching(
    filter: LibraryFilter,
    search: String,
): List<DownloadJob> {
    val query = search.trim()
    return filter { item ->
        (filter.type == null || item.type == filter.type) &&
            (item.title.contains(query, ignoreCase = true) || item.author?.contains(query, ignoreCase = true) == true)
    }
}
