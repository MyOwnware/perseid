package app.myownware.perseid.feature.library

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.download.DownloadJob
import kotlinx.coroutines.channels.Channel

/** Keeps the dragged file under the finger and swaps it with the file it passes over. */
@Stable
internal class LibraryOrder(
    private val list: LazyListState,
    private val save: (List<String>) -> Unit,
) {
    private var saved: List<String> = emptyList()
    private var moving by mutableStateOf<List<String>?>(null)
    var dragged by mutableStateOf<String?>(null)
        private set
    private var dragDelta by mutableFloatStateOf(0f)
    private var startOffset by mutableIntStateOf(0)
    internal val scroll = Channel<Float>(Channel.CONFLATED)

    val draggedOffset: Float
        get() = draggedItem()?.let { startOffset + dragDelta - it.offset } ?: 0f

    // Until the database returns the dropped order, show that one instead of the stored one.
    fun arrange(files: List<DownloadJob>): List<DownloadJob> {
        val byId = files.associateBy(DownloadJob::id)
        val pending = moving?.takeIf { it.size == files.size && it.all(byId::containsKey) }
        return pending?.mapNotNull(byId::get) ?: files
    }

    fun settle(ids: List<String>) {
        saved = ids
        if (dragged == null && (moving == ids || moving?.toSet() != ids.toSet())) moving = null
    }

    fun start(id: String) {
        val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id } ?: return
        moving = saved
        dragged = id
        startOffset = item.offset
        dragDelta = 0f
    }

    fun drag(amount: Float) {
        dragDelta += amount
        val item = draggedItem() ?: return
        val top = item.offset + draggedOffset
        val middle = (top + item.size / 2f).toInt()
        val target =
            list.layoutInfo.visibleItemsInfo.firstOrNull {
                it.key != item.key && it.contentType == FILE_CONTENT && middle in it.offset until it.offset + it.size
            }
        if (target != null) {
            move(item.key as String, target.key as String)
        } else {
            val bottomOverflow = (top + item.size - list.layoutInfo.viewportEndOffset).coerceAtLeast(0f)
            val topOverflow = (top - list.layoutInfo.viewportStartOffset).coerceAtMost(0f)
            val overflow = if (dragDelta > 0) bottomOverflow else topOverflow
            if (overflow != 0f) scroll.trySend(overflow)
        }
    }

    fun stop() {
        dragged = null
        val order = moving
        if (order == null || order == saved) moving = null else save(order)
    }

    fun shift(
        id: String,
        by: Int,
    ) {
        val from = saved.indexOf(id)
        val to = from + by
        if (from >= 0 && to in saved.indices) {
            moving = null
            save(saved.moved(from, to))
        }
    }

    private fun move(
        id: String,
        over: String,
    ) {
        val order = moving ?: return
        moving = order.moved(order.indexOf(id), order.indexOf(over))
    }

    private fun draggedItem(): LazyListItemInfo? = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == dragged }
}

@Composable
internal fun rememberLibraryOrder(
    list: LazyListState,
    save: (List<String>) -> Unit,
): LibraryOrder {
    val order = remember(list) { LibraryOrder(list, save) }
    LaunchedEffect(order) {
        for (distance in order.scroll) list.scrollBy(distance)
    }
    return order
}

@Composable
internal fun ReorderHandle(
    order: LibraryOrder,
    id: String,
) {
    Box(
        Modifier.size(DesignSize.TouchTarget).dragToReorder(order, id),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_drag_indicator),
            stringResource(R.string.library_reorder),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Modifier.dragToReorder(
    order: LibraryOrder,
    id: String,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val up = stringResource(R.string.library_move_up)
    val down = stringResource(R.string.library_move_down)
    return semantics {
        customActions =
            listOf(
                CustomAccessibilityAction(up) {
                    order.shift(id, -1)
                    true
                },
                CustomAccessibilityAction(down) {
                    order.shift(id, 1)
                    true
                },
            )
    }.pointerInput(order, id) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                order.start(id)
            },
            onDrag = { change, amount ->
                change.consume()
                order.drag(amount.y)
            },
            onDragEnd = order::stop,
            onDragCancel = order::stop,
        )
    }
}

internal const val FILE_CONTENT = "file"
