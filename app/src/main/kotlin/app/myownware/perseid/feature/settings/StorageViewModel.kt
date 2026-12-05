package app.myownware.perseid.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.myownware.perseid.core.download.UnfinishedStorage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.io.UncheckedIOException

internal data class StorageState(
    val bytes: Long? = null,
    val clearing: Boolean = false,
    val failed: Boolean = false,
)

internal class StorageViewModel(
    private val storage: UnfinishedStorage,
    private val deleteSaved: suspend () -> Boolean,
) : ViewModel() {
    private val values = MutableStateFlow(StorageState())
    val state = values.asStateFlow()
    private var updateJob: Job? = null

    fun refresh() = update(clear = false)

    fun clear() = update(clear = true)

    private fun update(clear: Boolean) {
        if (values.value.clearing || (!clear && updateJob?.isActive == true)) return
        updateJob?.cancel()
        values.value = values.value.copy(clearing = clear, failed = false)
        updateJob =
            viewModelScope.launch {
                values.value =
                    try {
                        val deleted = !clear || deleteSaved()
                        if (clear) storage.clear()
                        StorageState(bytes = storage.mediaBytes(), failed = !deleted)
                    } catch (_: IOException) {
                        values.value.copy(clearing = false, failed = true)
                    } catch (_: UncheckedIOException) {
                        values.value.copy(clearing = false, failed = true)
                    }
            }
    }
}
