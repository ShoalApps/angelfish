@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.shoalapps.swordfish.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import android.text.format.Formatter
import io.github.shoalapps.swordfish.AppLanguage
import io.github.shoalapps.swordfish.data.OfflineVideo
import io.github.shoalapps.swordfish.data.RemovedVideo
import androidx.compose.foundation.clickable
import io.github.shoalapps.swordfish.data.DownloadErrors
import androidx.compose.ui.unit.dp
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.VideoItem

@Composable
fun DownloadButton(video: VideoItem) {
    val downloads by AppGraph.offline.videos.collectAsState()
    val progress by AppGraph.offline.progress.collectAsState()
    val entry = downloads.firstOrNull { it.video.id == video.id }
    if (!video.isLive) FilledTonalButton(onClick = { AppGraph.offline.keep(video, audioOnly = entry?.error != null && entry.audioOnly) }) {
        Text(when {
            entry?.audioOnly == true && entry.complete -> "Download video"
            entry?.kept == true && entry.complete -> "Downloaded"
            entry?.error != null -> "Retry download"
            entry?.kept == true -> progress[video.id]?.let { "Downloading $it%" } ?: "Download queued"
            else -> "Download"
        })
    }
}

/** Just the sound, for talks and music: far smaller than the video. */
@Composable
fun SaveAudioButton(video: VideoItem) {
    val downloads by AppGraph.offline.videos.collectAsState()
    val entry = downloads.firstOrNull { it.video.id == video.id }
    if (!video.isLive && entry?.audioOnly != true && entry?.kept != true) OutlinedButton(onClick = { AppGraph.offline.keep(video, audioOnly = true) }) { Text("Save audio") }
}

/** How many downloads show before "Show all". */
private const val SHORT_LIST = 5

/** Saved videos, newest first, on the You tab. */
@Composable
fun Downloads(onVideo: (VideoItem) -> Unit) {
    val offline = AppGraph.offline
    val downloads by offline.videos.collectAsState()
    val removed by offline.removed.collectAsState()
    val progress by offline.progress.collectAsState()
    var all by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val sizes = remember(downloads) { downloads.filter { it.complete }.associate { it.video.id to offline.size(it.video.id) } }
    // A video just removed keeps its place in the list, with a way back.
    val rows = remember(downloads, removed) {
        val list: MutableList<Any> = downloads.toMutableList()
        removed.sortedBy { it.index }.forEach { list.add(it.index.coerceAtMost(list.size), it) }
        list.asReversed().toList()
    }

    Column(Modifier.fillMaxWidth()) {
        Text("Downloads", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp))
        Text(
            if (rows.isEmpty()) "Tap Download on a video to keep it offline."
            else if (sizes.isEmpty()) "Saved videos stay until you remove them. Automatic copies come from your subscriptions and change as they post."
            else "Using ${Formatter.formatShortFileSize(context, sizes.values.sum())} on this phone",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        )
        (if (all) rows else rows.take(SHORT_LIST)).forEach { row ->
            when (row) {
                is OfflineVideo -> key(row.video.id) {
                    DownloadRow(row, sizes[row.video.id], progress[row.video.id], onPlay = { onVideo(row.video) })
                }
                is RemovedVideo -> key("removed-" + row.entry.video.id) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Removed", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            row.entry.video.title.ifBlank { row.entry.video.id },
                            localise = false,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        )
                        TextButton(onClick = { offline.undoRemove(row) }) { Text("Undo") }
                    }
                }
            }
        }
        if (rows.size > SHORT_LIST) TextButton(onClick = { all = !all }, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(if (all) "Show less" else "Show all ${rows.size}")
        }
    }
}

@Composable
private fun DownloadRow(entry: OfflineVideo, size: Long?, percent: Int?, onPlay: () -> Unit) {
    val video = entry.video
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().clickable(enabled = entry.complete, onClickLabel = AppLanguage.text("Play"), onClick = onPlay)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Row {
            Thumbnail(
                video.copy(thumbnail = video.thumbnail ?: "https://i.ytimg.com/vi/${video.id}/hqdefault.jpg"),
                null,
                Modifier.width(132.dp),
                corner = 8.dp,
            )
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(video.title.ifBlank { video.id }, localise = false, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val status = when {
                    entry.error != null -> AppLanguage.text(DownloadErrors.message(entry.error))
                    entry.complete -> listOfNotNull(
                        video.channelName.takeIf { it.isNotBlank() },
                        size?.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(context, it) },
                        if (entry.audioOnly) AppLanguage.text("Audio only") else null,
                        if (!entry.kept) AppLanguage.text("Automatic") else null,
                    ).joinToString(" · ")
                    percent != null -> AppLanguage.text("Downloading $percent%")
                    else -> AppLanguage.text("Queued - waiting for an allowed connection")
                }
                Text(
                    status,
                    localise = false,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (entry.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    // A failure has to be readable to the end: the advice comes last.
                    maxLines = if (entry.error != null) 8 else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (entry.error != null || !entry.kept) TextButton(
                    onClick = { AppGraph.offline.keep(video, entry.audioOnly) },
                    contentPadding = PaddingValues(horizontal = 0.dp),
                ) { Text(if (entry.error != null) "Retry" else "Keep") }
            }
            IconButton(onClick = { AppGraph.offline.remove(video.id) }) {
                if (entry.complete) Icon(Icons.Rounded.DeleteOutline, "Remove") else Icon(Icons.Rounded.Close, "Cancel")
            }
        }
        if (percent != null && !entry.complete) LinearWavyProgressIndicator(
            progress = { percent / 100f },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, end = 12.dp),
        )
    }
}
