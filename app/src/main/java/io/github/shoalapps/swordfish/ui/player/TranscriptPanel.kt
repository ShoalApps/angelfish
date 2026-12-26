package io.github.shoalapps.swordfish.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.data.formatDuration
import io.github.shoalapps.swordfish.player.CaptionTrack
import io.github.shoalapps.swordfish.player.Cue
import io.github.shoalapps.swordfish.player.Transcript
import io.github.shoalapps.swordfish.player.TranscriptLine
import kotlinx.coroutines.CancellationException

/**
 * Everything said in the video. It follows along as the video plays, until you scroll or search;
 * tapping a line goes to that moment.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TranscriptPanel(
    tracks: List<CaptionTrack>,
    positionMs: () -> Long,
    load: suspend (CaptionTrack) -> List<Cue>,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
) {
    var track by remember(tracks) { mutableStateOf(Transcript.preferred(tracks)) }
    var lines by remember(track) { mutableStateOf<List<TranscriptLine>?>(null) }
    var failed by remember(track) { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var following by remember { mutableStateOf(true) }
    LaunchedEffect(track, attempt) {
        failed = false
        try {
            val found = track?.let { Transcript.lines(load(it)) }.orEmpty()
            // An empty file is YouTube refusing, not a silent video: those have no captions to offer.
            failed = found.isEmpty()
            lines = found
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    val all = lines.orEmpty()
    val shown = remember(all, query) { Transcript.search(all, query) }
    val now by remember(all) { derivedStateOf { Transcript.indexAt(all, positionMs()) } }
    val state = rememberLazyListState()
    val dragged by state.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) following = false }
    LaunchedEffect(now, following, query, all) {
        // One line above it stays in view, so you can see what was just said.
        if (following && query.isBlank() && now >= 0) state.animateScrollToItem((now - 1).coerceAtLeast(0))
    }

    Column(modifier.fillMaxWidth()) {
        PanelHeader("Transcript", onDismiss)
        OutlinedTextField(
            query,
            { query = it },
            placeholder = { Text("Search the transcript") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") } },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (tracks.size > 1) LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tracks) { t ->
                FilterChip(t == track, { track = t }, { Text(t.label) }, shape = RoundedCornerShape(8.dp))
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                failed -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Couldn't load the transcript")
                    TextButton(onClick = { attempt++ }) { Text("Try again") }
                }
                lines == null -> LoadingIndicator(Modifier.align(Alignment.Center))
                shown.isEmpty() -> Text("No matches", modifier = Modifier.align(Alignment.Center))
                else -> LazyColumn(Modifier.fillMaxWidth().testTag("transcript"), state = state, contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 80.dp)) {
                    itemsIndexed(shown) { _, line ->
                        val current = now >= 0 && line === all[now]
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (current) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                                .clickable { onSeek(line.startMs); following = true }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                formatDuration(line.startMs / 1000),
                                localise = false,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.widthIn(min = 48.dp),
                            )
                            Text(line.text, localise = false, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            if (!following && query.isBlank() && now >= 0) {
                FilledTonalButton(onClick = { following = true }, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)) { Text("Follow the video") }
            }
        }
    }
}
