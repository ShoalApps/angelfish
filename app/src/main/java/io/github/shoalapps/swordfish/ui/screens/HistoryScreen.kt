@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.AppLanguage
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.data.HistoryRange
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.byDayWatched
import io.github.shoalapps.swordfish.data.searchVideos
import io.github.shoalapps.swordfish.ui.components.*
import kotlinx.coroutines.launch

/** Everything in the history kept on this phone, which is separate from the YouTube account's. */
@Composable
fun HistoryScreen(onBack: () -> Unit, onVideo: (VideoItem) -> Unit) {
    val history by AppGraph.store.history.collectAsState()
    val times by AppGraph.store.historyTimes.collectAsState()
    val settings by AppGraph.store.settings.collectAsState()
    val cookie by AppGraph.store.cookie.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var clear by remember { mutableStateOf(false) }
    val matches = remember(history, query) { searchVideos(history, query) }
    val days = remember(matches, times) { matches.byDayWatched(times, System.currentTimeMillis()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removedText = AppLanguage.text("Removed from history")
    val undoText = AppLanguage.text("Undo")
    val picking = rememberPicking()
    val importing = rememberHistoryImport()
    fun remove(ids: Set<String>) {
        val removed = history.withIndex().filter { it.value.id in ids }
        val watched = times.filterKeys { it in ids }
        AppGraph.store.removeFromHistory(ids)
        scope.launch {
            val answer = snackbar.showSnackbar(removedText, undoText, duration = SnackbarDuration.Short)
            if (answer == SnackbarResult.ActionPerformed) AppGraph.store.putBackInHistory(removed, watched)
        }
    }
    if (clear) ClearHistoryDialog(
        // Without times, there is nothing to choose between.
        ranges = if (times.isEmpty()) listOf(HistoryRange.ALL) else HistoryRange.entries,
        onDismiss = { clear = false },
        onClear = { AppGraph.store.clearHistory(it); query = ""; clear = false },
    )
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = LocalBottomPadding.current)) },
        topBar = {
            if (picking.active) PickingBar(picking, matches, "Remove from history", onRemove = ::remove)
            else TopAppBar(
                title = { Text("History") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                actions = {
                    if (importing.busy) CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp))
                    else IconButton(onClick = importing.start) { Icon(Icons.Rounded.FileOpen, "Import YouTube history") }
                    TextButton(onClick = { clear = true }, enabled = history.isNotEmpty()) { Text("Clear history") }
                },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()),
            contentPadding = listPadding(LocalBottomPadding.current)) {
            item(key = "pause") {
                ListItem(
                    headlineContent = { Text("Pause history") },
                    supportingContent = { Text("Videos you watch aren't added to the history on this phone") },
                    trailingContent = { Switch(checked = settings.pauseHistory, onCheckedChange = null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.toggleable(value = settings.pauseHistory, role = Role.Switch) { on ->
                        AppGraph.store.updateSettings { it.copy(pauseHistory = on) }
                    },
                )
            }
            item(key = "note") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text("Saved on this phone", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (cookie?.contains("SAPISID") == true) {
                        Text("Your YouTube account history is separate and isn't changed here.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (history.isEmpty()) {
                item(key = "empty") {
                    EmptyState(Icons.Rounded.History, "No history yet", "Videos you watch will appear here.") {
                        FilledTonalButton(onClick = importing.start, enabled = !importing.busy) { Text("Import YouTube history") }
                    }
                }
            } else {
                item(key = "search") {
                    VideoSearchField(query, "Search history") { query = it; picking.clear() }
                }
                if (matches.isEmpty()) {
                    item(key = "no-matches") { NoMatches() }
                }
                days.forEach { (day, videos) ->
                    if (day != null) item(key = "day-${day.name}") {
                        Text(day.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            modifier = Modifier.animateItem().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
                                .semantics { heading() })
                    }
                    items(videos, key = { "h" + it.id }) { video ->
                        VideoRow(video, { onVideo(video) }, Modifier.animateItem(), onRemove = { remove(setOf(video.id)) }, picking = picking)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClearHistoryDialog(ranges: List<HistoryRange>, onDismiss: () -> Unit, onClear: (HistoryRange) -> Unit) {
    var range by rememberSaveable { mutableStateOf(HistoryRange.ALL) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clear history?") },
        text = {
            Column {
                Text("This removes videos from the history on this phone.")
                if (ranges.size > 1) Column(Modifier.selectableGroup().padding(top = 12.dp)) {
                    ranges.forEach { r ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(selected = r == range, role = Role.RadioButton) { range = r },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = r == range, onClick = null)
                            Text(r.label, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onClear(range) }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
