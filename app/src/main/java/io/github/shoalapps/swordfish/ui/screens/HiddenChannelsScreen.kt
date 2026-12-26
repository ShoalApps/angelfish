@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.screens

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.ui.components.EmptyState
import io.github.shoalapps.swordfish.ui.components.LocalBottomPadding
import io.github.shoalapps.swordfish.ui.components.listPadding

/** Channels hidden from a video's menu, each with a way back. */
@Composable
fun HiddenChannelsScreen(onBack: () -> Unit) {
    val hidden by AppGraph.store.hiddenChannels.collectAsState()
    val turnedDown by AppGraph.store.turnedDown.collectAsState()
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Hidden channels") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()),
            contentPadding = listPadding(LocalBottomPadding.current),
        ) {
            if (turnedDown.isNotEmpty()) item(key = "turnedDown") {
                ListItem(
                    headlineContent = { Text("Videos you're not interested in") },
                    supportingContent = { Text("Clear them to let them be suggested again.") },
                    trailingContent = { TextButton(onClick = { AppGraph.store.clearTurnedDown() }) { Text("Clear") } },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.animateItem(),
                )
            }
            if (hidden.isEmpty()) item {
                EmptyState(
                    Icons.Rounded.VisibilityOff,
                    "No hidden channels",
                    "Choose Hide this channel in a video's menu and it will stop appearing in your feeds, search and suggestions.",
                )
            }
            items(hidden, key = { it.url }) { channel ->
                ListItem(
                    headlineContent = {
                        Text(channel.name.ifBlank { channel.url }, localise = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    trailingContent = {
                        TextButton(onClick = { AppGraph.store.unhideChannel(channel.url) }) { Text("Unhide") }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}
