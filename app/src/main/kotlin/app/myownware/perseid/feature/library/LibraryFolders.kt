package app.myownware.perseid.feature.library

import app.myownware.perseid.core.download.DownloadJob
import app.myownware.perseid.core.download.LibraryDao
import app.myownware.perseid.core.download.LibraryFolder
import app.myownware.perseid.core.download.OrderDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class LibraryFolders(
    private val dao: LibraryDao,
    private val order: OrderDao,
) {
    val folders = dao.folders()

    suspend fun create(name: String): Long {
        val folder = LibraryFolder(name = name.trim())
        return withContext(Dispatchers.IO) { dao.insertFolder(folder) }
    }

    suspend fun rename(
        folder: LibraryFolder,
        name: String,
    ) = withContext(Dispatchers.IO) { dao.renameFolder(folder.id, name.trim()) }

    suspend fun delete(folder: LibraryFolder) = withContext(Dispatchers.IO) { dao.deleteFolder(folder.id) }

    suspend fun move(
        item: DownloadJob,
        folderId: Long?,
    ) = withContext(Dispatchers.IO) { dao.moveToFolder(item.id, folderId) }

    suspend fun reorder(ids: List<String>) = withContext(Dispatchers.IO) { order.reorder(ids) }
}

internal fun <T> List<T>.moved(
    from: Int,
    to: Int,
): List<T> = toMutableList().apply { add(to, removeAt(from)) }

internal const val FOLDER_NAME_MAX_LENGTH = 40

internal enum class FolderNameProblem { Blank, Taken }

internal fun folderNameProblem(
    name: String,
    folders: List<LibraryFolder>,
    editing: LibraryFolder? = null,
): FolderNameProblem? {
    val trimmed = name.trim()
    return when {
        trimmed.isEmpty() -> FolderNameProblem.Blank
        folders.any { it.id != editing?.id && it.name.equals(trimmed, ignoreCase = true) } -> FolderNameProblem.Taken
        else -> null
    }
}

internal fun List<DownloadJob>.visibleIn(
    folder: LibraryFolder?,
    filter: LibraryFilter,
    search: String,
): List<DownloadJob> {
    val place =
        when {
            folder != null -> filter { it.folderId == folder.id }
            search.isNotBlank() -> this
            else -> filter { it.folderId == null }
        }
    return place.matching(filter, search)
}
