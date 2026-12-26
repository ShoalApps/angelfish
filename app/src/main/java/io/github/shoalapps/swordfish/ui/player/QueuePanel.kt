package io.github.shoalapps.swordfish.ui.player

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AssistChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.AppLanguage
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.formatDuration
import io.github.shoalapps.swordfish.ui.components.DragRow
import io.github.shoalapps.swordfish.ui.components.rememberDragOrder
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
    var before by remember { mutableStateOf<List<VideoItem>?>(null) }
    LaunchedEffect(before) { if (before != null) { delay(6_000); before = null } }
    val list = rememberLazyListState()
    val order = rememberDragOrder(list, queue) { store.reorderQueue(it) }

    fun take(change: () -> Unit) { before = store.queue.value; change() }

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
            if (order.items.isEmpty()) item {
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
            items(order.items, key = { it.id }) { video ->
                DragRow(order, video, onClick = { onPlay(video) }, onMove = { store.moveInQueue(video.id, it) }) {
                    IconButton(onClick = { take { store.removeFromQueue(video.id) } }) { Icon(Icons.Rounded.Close, "Remove") }
                }
            }
        }
    }
}

@Composable
private fun QueueChip(icon: ImageVector, label: String, onClick: () -> Unit) {
    AssistChip(onClick, label = { Text(label) }, leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) })
}
