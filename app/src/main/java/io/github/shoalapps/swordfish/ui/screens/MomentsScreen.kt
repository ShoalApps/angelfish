@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.asText
import io.github.shoalapps.swordfish.data.byVideo
import io.github.shoalapps.swordfish.data.search
import io.github.shoalapps.swordfish.ui.components.*

/** Every saved moment, under the video it belongs to. */
@Composable
fun MomentsScreen(onBack: () -> Unit, onOpen: (VideoItem, Long) -> Unit) {
    val moments by AppGraph.store.moments.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val videos = remember(moments, query) { moments.search(query).byVideo() }
    val context = LocalContext.current
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Moments") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()), contentPadding = listPadding(LocalBottomPadding.current)) {
            if (moments.isEmpty()) {
                item(key = "empty") { EmptyState(Icons.Rounded.BookmarkBorder, "No moments yet", "Tap Moments under a video to mark the point you're at, with a note.") }
                return@LazyColumn
            }
            item(key = "search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    singleLine = true,
                    placeholder = { Text("Search moments") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") } },
                )
            }
            if (videos.isEmpty()) item(key = "none") { Text("No matches", modifier = Modifier.padding(16.dp)) }
            videos.forEach { own ->
                val video = own.first().video
                item(key = "v" + video.id) { VideoRow(video, { onOpen(video, 0) }, Modifier.animateItem()) }
                items(own, key = { it.id }) { m ->
                    MomentRow(m, { onOpen(m.video, m.positionMs) }, { AppGraph.store.removeMoment(m.id) }, Modifier.animateItem())
                }
                item(key = "s" + video.id) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).animateItem(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { shareVideo(context, own.asText()) }) { Text("Share these moments") }
                    }
                }
            }
        }
    }
}
