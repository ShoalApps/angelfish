package io.github.shoalapps.swordfish.ui.components

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.AppLanguage
import io.github.shoalapps.swordfish.data.OfflinePolicy
import io.github.shoalapps.swordfish.data.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Saves a playlist for offline, or stops what's left of that. [shown] is what's known of the list so far;
 * [everything] hands over all of it, which can take a moment.
 */
@Composable
fun PlaylistDownloadButton(shown: List<VideoItem>, enabled: Boolean = true, everything: ((List<VideoItem>) -> Unit) -> Unit = { it(shown) }) {
    val context = LocalContext.current
    val downloads by AppGraph.offline.videos.collectAsState()
    var asking by remember { mutableStateOf<List<VideoItem>?>(null) }
    var soundOnly by remember { mutableStateOf(false) }
    val unfinished = remember(downloads, shown) {
        val ids = shown.mapTo(HashSet()) { it.id }
        downloads.any { it.kept && !it.complete && it.error == null && it.video.id in ids }
    }

    asking?.let { videos ->
        val settings by AppGraph.store.settings.collectAsState()
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text("Download this playlist?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${videos.size} videos to download, and ${Formatter.formatShortFileSize(context, context.filesDir.usableSpace)} free on this phone.")
                    if (videos.size == OfflinePolicy.MOST_AT_ONCE) Text("Long playlists are downloaded in parts. Come back for the next one.")
                    if (settings.downloadWifiOnly) Text("Downloads wait for Wi-Fi.")
                    Row(
                        Modifier.fillMaxWidth().toggleable(soundOnly, role = Role.Checkbox) { soundOnly = it }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(soundOnly, onCheckedChange = null)
                        Text("Only the sound, which takes far less room")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    asking = null
                    AppGraph.scope.launch(Dispatchers.IO) { AppGraph.offline.keepAll(videos, soundOnly) }
                    toast(context, AppLanguage.translate("Downloads are in the You tab"))
                }) { Text("Download") }
            },
            dismissButton = { TextButton(onClick = { asking = null }) { Text("Cancel") } },
        )
    }

    if (unfinished) OutlinedButton(onClick = {
        everything { all -> AppGraph.scope.launch(Dispatchers.IO) { AppGraph.offline.stopAll(all.map { it.id }) } }
    }, enabled = enabled) { Text("Stop downloading") }
    else OutlinedButton(onClick = {
        everything { all ->
            val wanted = OfflinePolicy.toKeep(all, AppGraph.offline.videos.value)
            if (wanted.isEmpty()) toast(context, AppLanguage.translate("Everything here is already downloaded")) else asking = wanted
        }
    }, enabled = enabled && shown.isNotEmpty()) { Text("Download all") }
}
