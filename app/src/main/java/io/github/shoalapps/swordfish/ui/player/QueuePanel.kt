package io.github.shoalapps.swordfish.ui.player

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AssistChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.AppLanguage
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.formatDuration
import io.github.shoalapps.swordfish.ui.components.Thumbnail
import io.github.shoalapps.swordfish.ui.components.rememberBranding
import io.github.shoalapps.swordfish.ui.components.toast
import kotlinx.coroutines.delay

/** What plays next. Drag a row by its handle to change the order; anything taken away can be put back for a moment. */
@Composable
internal fun QueuePanel(
    message: String?,
    modifier: Modifier,
    onPlay: (VideoItem) -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    val store = AppGraph.store
    val context = LocalContext.current
    val queue by store.queue.collectAsState()
    // The list on screen. It follows the queue, except while a row is under your finger.
    var order by remember { mutableStateOf(store.queue.value) }
    var dragged by remember { mutableStateOf<String?>(null) }
    var dragBy by remember { mutableFloatStateOf(0f) }
    var before by remember { mutableStateOf<List<VideoItem>?>(null) }
    LaunchedEffect(queue) { if (dragged == null) order = queue }
    LaunchedEffect(before) { if (before != null) { delay(6_000); before = null } }
    val list = rememberLazyListState()

    fun drag(id: String, by: Float) {
        dragBy += by
        val rows = list.layoutInfo.visibleItemsInfo
        while (true) {
            val from = order.indexOfFirst { it.id == id }
            if (from < 0) return
            val to = if (dragBy > 0) from + 1 else from - 1
            val neighbour = order.getOrNull(to)
            // Nothing beyond the ends to change places with.
            if (neighbour == null) { dragBy = 0f; return }
            val height = rows.firstOrNull { it.key == neighbour.id }?.size ?: return
            if (kotlin.math.abs(dragBy) <= height / 2f) return
            // The list holds on to its first row; without this it would follow that row down.
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
            order = order.toMutableList().apply { add(to, removeAt(from)) }
            dragBy -= if (to > from) height else -height
        }
    }

    fun drop() {
        if (dragged == null) return
        store.reorderQueue(order.map { it.id })
        dragged = null
        dragBy = 0f
        order = store.queue.value
    }

    fun take(change: () -> Unit) { before = store.queue.value; change() }

    // Near an edge, the list moves along so a row can go further than the screen shows.
    val edge = with(LocalDensity.current) { 48.dp.toPx() }
    LaunchedEffect(dragged) {
        val id = dragged ?: return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val row = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id } ?: continue
            val top = row.offset + dragBy
            val step = when {
                dragBy < 0 && top < list.layoutInfo.viewportStartOffset -> -edge / 6
                dragBy > 0 && top + row.size > list.layoutInfo.viewportEndOffset - list.layoutInfo.afterContentPadding -> edge / 6
                else -> 0f
            }
            if (step != 0f) drag(id, list.scrollBy(step))
        }
    }

    Column(modifier.fillMaxWidth()) {
        val length = queue.sumOf { it.durationSec.coerceAtLeast(0) }
        PanelHeader(
            "Queue", onDismiss,
            count = if (queue.isEmpty()) null else listOf(queue.size.toString(), formatDuration(length)).filter { it.isNotEmpty() }.joinToString(" · "),
        )
        if (queue.isNotEmpty()) LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { QueueChip(Icons.Rounded.SkipNext, "Next", onNext) }
            if (queue.size > 1) item { QueueChip(Icons.Rounded.Shuffle, "Shuffle") { store.reorderQueue(queue.map { it.id }.shuffled()) } }
            item {
                QueueChip(Icons.AutoMirrored.Rounded.PlaylistAdd, "Save as playlist") {
                    val day = DateUtils.formatDateTime(context, System.currentTimeMillis(), DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)
                    store.savePlaylist(AppLanguage.translate("Queue") + " · " + day, queue)
                    toast(context, "Saved as a playlist")
                }
            }
            item { QueueChip(Icons.Rounded.DeleteSweep, "Clear") { take { store.clearQueue() } } }
        }
        message?.let { Text(it, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall) }
        before?.let { old ->
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Removed from the queue", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { store.restoreToQueue(old); before = null }) { Text("Undo") }
            }
        }
        LazyColumn(Modifier.weight(1f).testTag("queue"), state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
            if (order.isEmpty()) item {
                Column(Modifier.padding(16.dp)) {
                    Text("Your queue is empty", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Choose Add to queue in a video's menu, and it plays after this one.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            items(order, key = { it.id }) { video ->
                val held = dragged == video.id
                QueueRow(
                    video, held,
                    if (held) Modifier.zIndex(1f).graphicsLayer { translationY = dragBy } else Modifier.animateItem(),
                    // Read by the gesture, which outlives any one drawing of the row.
                    handle = Modifier.pointerInput(video.id) {
                        detectDragGestures(
                            onDragStart = { dragBy = 0f; dragged = video.id },
                            onDragEnd = { drop() },
                            onDragCancel = { drop() },
                        ) { change, amount -> change.consume(); drag(video.id, amount.y) }
                    },
                    onPlay = { onPlay(video) },
                    onMove = { store.moveInQueue(video.id, it) },
                    onRemove = { take { store.removeFromQueue(video.id) } },
                )
            }
        }
    }
}

@Composable
private fun QueueChip(icon: ImageVector, label: String, onClick: () -> Unit) {
    AssistChip(onClick, label = { Text(label) }, leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) })
}

@Composable
private fun QueueRow(
    video: VideoItem,
    held: Boolean,
    modifier: Modifier,
    handle: Modifier,
    onPlay: () -> Unit,
    onMove: (Int) -> Boolean,
    onRemove: () -> Unit,
) {
    val branding = rememberBranding(video)
    val up = AppLanguage.text("Move up")
    val down = AppLanguage.text("Move down")
    Surface(
        modifier.fillMaxWidth(),
        color = if (held) MaterialTheme.colorScheme.surfaceContainerHighest else androidx.compose.ui.graphics.Color.Transparent,
        shadowElevation = if (held) 6.dp else 0.dp,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .clickable(onClick = onPlay)
                // Dragging isn't possible with a screen reader, so the same moves are in its menu.
                .semantics {
                    customActions = listOf(CustomAccessibilityAction(up) { onMove(-1) }, CustomAccessibilityAction(down) { onMove(1) })
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(handle.testTag("queueHandle").size(48.dp), contentAlignment = Alignment.Center) {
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
            IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, "Remove") }
        }
    }
}
