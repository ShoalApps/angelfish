package io.github.shoalapps.swordfish.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.data.Moment
import io.github.shoalapps.swordfish.data.formatDuration

/** One moment: its time, its note, and a way to remove it. */
@Composable
fun MomentRow(moment: Moment, onOpen: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            formatDuration(moment.positionMs / 1000),
            localise = false,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.widthIn(min = 48.dp),
        )
        Box(Modifier.weight(1f)) {
            if (moment.note.isBlank()) Text("No note", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else Text(moment.note, localise = false, style = MaterialTheme.typography.bodyLarge)
        }
        IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, "Remove moment") }
    }
}

/**
 * Saves the point the video is at, and lists the ones saved before. The time stands still from the
 * first letter of a note, so writing it doesn't lose the place.
 */
@Composable
fun MomentsEditor(
    moments: List<Moment>,
    positionMs: () -> Long,
    onSave: (Long, String) -> Unit,
    onOpen: (Moment) -> Unit,
    onRemove: (Moment) -> Unit,
    modifier: Modifier = Modifier,
) {
    var note by remember { mutableStateOf("") }
    var heldMs by remember { mutableLongStateOf(0L) }
    val at = if (note.isEmpty()) positionMs() else heldMs
    val focus = LocalFocusManager.current
    Column(modifier.fillMaxWidth()) {
        OutlinedTextField(
            note,
            { text ->
                if (note.isEmpty()) heldMs = positionMs()
                note = text.take(Moment.MAX_NOTE)
            },
            label = { Text("Note, if you like") },
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("momentNote"),
        )
        Button(
            onClick = { onSave(at, note.trim()); note = ""; focus.clearFocus() },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) { Text("Save ${formatDuration(at / 1000)}") }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 80.dp)) {
            items(moments, key = { it.id }) { m -> MomentRow(m, { onOpen(m) }, { onRemove(m) }, Modifier.animateItem()) }
        }
    }
}
