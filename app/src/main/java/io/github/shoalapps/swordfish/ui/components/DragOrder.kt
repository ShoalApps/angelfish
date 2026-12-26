package io.github.shoalapps.swordfish.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppLanguage
import io.github.shoalapps.swordfish.data.VideoItem
import kotlin.math.abs

/**
 * A list of videos whose rows, keyed by the video's id, can be dragged into another order.
 * [items] is what to show: the stored list, except while a row is under your finger.
 */
@Stable
class DragOrder(private val list: LazyListState, stored: List<VideoItem>, private val onDrop: (List<String>) -> Unit) {
    var items by mutableStateOf(stored)
        private set
    var dragged by mutableStateOf<String?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set

    /** The stored list has changed. */
    internal fun follow(stored: List<VideoItem>) { if (dragged == null) items = stored }

    internal fun start(id: String) { offset = 0f; dragged = id }

    internal fun drag(id: String, amount: Float) {
        offset += amount
        val rows = list.layoutInfo.visibleItemsInfo
        while (true) {
            val from = items.indexOfFirst { it.id == id }
            if (from < 0) return
            val to = if (offset > 0) from + 1 else from - 1
            val neighbour = items.getOrNull(to)
            // Nothing beyond the ends to change places with.
            if (neighbour == null) { offset = 0f; return }
            val height = rows.firstOrNull { it.key == neighbour.id }?.size ?: return
            if (abs(offset) <= height / 2f) return
            // The list holds on to its first row; without this it would follow that row down.
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
            items = items.toMutableList().apply { add(to, removeAt(from)) }
            offset -= if (to > from) height else -height
        }
    }

    internal fun drop() {
        if (dragged == null) return
        dragged = null
        offset = 0f
        onDrop(items.map { it.id })
    }

    /** Near an edge, the list moves along so a row can go further than the screen shows. */
    internal suspend fun scrollAlong(speed: Float) {
        val id = dragged ?: return
        while (true) {
            withFrameNanos { }
            val row = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id } ?: continue
            val top = row.offset + offset
            val step = when {
                offset < 0 && top < list.layoutInfo.viewportStartOffset -> -speed
                offset > 0 && top + row.size > list.layoutInfo.viewportEndOffset - list.layoutInfo.afterContentPadding -> speed
                else -> 0f
            }
            if (step != 0f) drag(id, list.scrollBy(step))
        }
    }
}

/** [onDrop] is given the ids in their new order, to store. */
@Composable
fun rememberDragOrder(list: LazyListState, stored: List<VideoItem>, onDrop: (List<String>) -> Unit): DragOrder {
    val store by rememberUpdatedState(onDrop)
    val order = remember(list) { DragOrder(list, stored) { store(it) } }
    LaunchedEffect(order, stored, order.dragged) { order.follow(stored) }
    val speed = with(LocalDensity.current) { 8.dp.toPx() }
    LaunchedEffect(order, order.dragged) { order.scrollAlong(speed) }
    return order
}

/** A row in a [DragOrder], with a handle to drag it by. Screen readers get the same moves from [onMove]. */
@Composable
fun LazyItemScope.DragRow(
    order: DragOrder,
    video: VideoItem,
    onClick: () -> Unit,
    onMove: (Int) -> Boolean,
    trailing: @Composable () -> Unit,
) {
    val held = order.dragged == video.id
    val branding = rememberBranding(video)
    val up = AppLanguage.text("Move up")
    val down = AppLanguage.text("Move down")
    Surface(
        (if (held) Modifier.zIndex(1f).graphicsLayer { translationY = order.offset } else Modifier.animateItem()).fillMaxWidth(),
        color = if (held) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent,
        shape = RoundedCornerShape(if (held) 12.dp else 0.dp),
        shadowElevation = if (held) 6.dp else 0.dp,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .clickable(onClick = onClick)
                .semantics {
                    customActions = listOf(CustomAccessibilityAction(up) { onMove(-1) }, CustomAccessibilityAction(down) { onMove(1) })
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .testTag("dragHandle")
                    .pointerInput(order, video.id) {
                        detectDragGestures(
                            onDragStart = { order.start(video.id) },
                            onDragEnd = { order.drop() },
                            onDragCancel = { order.drop() },
                        ) { change, amount -> change.consume(); order.drag(video.id, amount.y) }
                    }
                    .size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.DragHandle, "Drag to reorder", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Thumbnail(video, branding, Modifier.width(108.dp), corner = 8.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    (branding?.title ?: video.title).ifBlank { video.id }, localise = false,
                    style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    video.channelName, localise = false, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            trailing()
        }
    }
}
