@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.searchHistory
import io.github.shoalapps.swordfish.ui.components.*

/** Everything in the history kept on this phone, which is separate from the YouTube account's. */
@Composable
fun HistoryScreen(onBack: () -> Unit, onVideo: (VideoItem) -> Unit) {
    val history by AppGraph.store.history.collectAsState()
    val settings by AppGraph.store.settings.collectAsState()
    val cookie by AppGraph.store.cookie.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var clear by remember { mutableStateOf(false) }
    val matches = remember(history, query) { searchHistory(history, query) }
    if (clear) AlertDialog(
        onDismissRequest = { clear = false },
        title = { Text("Clear history?") },
        text = { Text("This removes every video from the history on this phone.") },
        confirmButton = { TextButton(onClick = { AppGraph.store.clearHistory(); query = ""; clear = false }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { clear = false }) { Text("Cancel") } },
    )
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("History") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                actions = { TextButton(onClick = { clear = true }, enabled = history.isNotEmpty()) { Text("Clear history") } },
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
                item(key = "empty") { EmptyState(Icons.Rounded.History, "No history yet", "Videos you watch will appear here.") }
            } else {
                item(key = "search") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        singleLine = true,
                        placeholder = { Text("Search history") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") }
                        },
                    )
                }
                if (matches.isEmpty()) {
                    item(key = "no-matches") { EmptyState(Icons.Rounded.Search, "No matches", "Try a different title or channel name.") }
                }
                items(matches, key = { "h" + it.id }) { video ->
                    VideoRow(video, { onVideo(video) }, Modifier.animateItem(),
                        onRemove = { AppGraph.store.removeFromHistory(video.id) })
                }
            }
        }
    }
}
