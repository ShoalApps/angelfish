@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.Sub
import io.github.shoalapps.swordfish.data.SubGroup
import io.github.shoalapps.swordfish.data.channelKey
import io.github.shoalapps.swordfish.data.has

/** All, then each group, then what can be done: change the one that's open, or start another. */
@Composable
fun SubGroupChips(groups: List<SubGroup>, selected: SubGroup?, onSelect: (SubGroup?) -> Unit, onEdit: (SubGroup) -> Unit, onNew: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    LazyRow(
        Modifier.testTag("subGroups"),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (groups.isNotEmpty()) item(key = "all") {
            FilterChip(selected == null, { onSelect(null) }, { Text("All") }, shape = shape)
        }
        items(groups, key = { it.id }) { g ->
            FilterChip(g.id == selected?.id, { onSelect(g) }, { Text(g.name, localise = false) }, shape = shape)
        }
        if (selected != null) item(key = "edit") {
            AssistChip({ onEdit(selected) }, { Text("Edit group") }, leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)) }, shape = shape)
        }
        item(key = "new") {
            AssistChip(onNew, { Text("New group") }, leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) }, shape = shape)
        }
    }
}

/** Names a group and chooses its channels. [group] is null for a new one. */
@Composable
fun SubGroupEditor(
    group: SubGroup?,
    subs: List<Sub>,
    onDismiss: () -> Unit,
    onSave: (String, Set<String>) -> Unit,
    onDelete: () -> Unit,
    /** Channels already ticked in a new group. */
    startWith: Set<String> = emptySet(),
) {
    var name by remember { mutableStateOf(group?.name.orEmpty()) }
    var channels by remember { mutableStateOf(group?.channels ?: startWith) }
    var query by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf(false) }
    // Members first when the sheet opens; they stay put while you tick others.
    val ordered = remember(subs) {
        val inside = group?.channels ?: startWith
        subs.sortedWith(compareBy({ channelKey(it.url) !in inside }, { it.name.lowercase() }))
    }
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text("Delete this group?") },
        text = { Text("You stay subscribed to its channels.") },
        confirmButton = { TextButton(onClick = onDelete) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (group == null) "New group" else "Edit group", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("groupName"))
            // Finding someone by name only helps once the list is longer than the screen.
            if (subs.size > 8) OutlinedTextField(query, { query = it }, label = { Text("Search channels") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            LazyColumn(Modifier.weight(1f, fill = false).testTag("groupChannels")) {
                items(ordered.filter { it.name.contains(query.trim(), ignoreCase = true) }, key = { it.url }) { sub ->
                    val key = channelKey(sub.url) ?: return@items
                    val on = key in channels
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(on, role = Role.Checkbox) { channels = if (it) channels + key else channels - key }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Avatar(sub.avatar, 40.dp)
                        Text(sub.name, localise = false, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Checkbox(on, onCheckedChange = null)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (group != null) TextButton(onClick = { deleting = true }) { Text("Delete") }
                Button(onClick = { onSave(name.trim(), channels) }, enabled = name.isNotBlank() && channels.isNotEmpty()) { Text("Save") }
            }
        }
    }
}

/** Puts one channel in groups, or takes it out. Only for channels you're subscribed to, as groups are made of those. */
@Composable
fun ChannelGroups(channel: Sub) {
    val subs by AppGraph.store.subs.collectAsState()
    val groups by AppGraph.store.subGroups.collectAsState()
    val key = channelKey(channel.url) ?: return
    if (subs.none { it.url == channel.url }) return
    var open by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    if (creating) SubGroupEditor(
        null,
        subs,
        onDismiss = { creating = false },
        onSave = { name, channels ->
            AppGraph.store.saveSubGroup(SubGroup(java.util.UUID.randomUUID().toString(), name, channels))
            creating = false
        },
        onDelete = {},
        startWith = setOf(key),
    )
    Box(Modifier.padding(start = 8.dp)) {
        AssistChip({ if (groups.isEmpty()) creating = true else open = true }, { Text("Add to group") }, leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) })
        DropdownMenu(open, { open = false }) {
            groups.forEach { g ->
                val inside = g.has(channel.url)
                DropdownMenuItem(
                    text = { Text(g.name, localise = false) },
                    leadingIcon = { Checkbox(inside, onCheckedChange = null) },
                    onClick = { AppGraph.store.saveSubGroup(g.copy(channels = if (inside) g.channels - key else g.channels + key)) },
                )
            }
            DropdownMenuItem(
                text = { Text("New group") },
                leadingIcon = { Icon(Icons.Rounded.Add, null) },
                onClick = { open = false; creating = true },
            )
        }
    }
}
