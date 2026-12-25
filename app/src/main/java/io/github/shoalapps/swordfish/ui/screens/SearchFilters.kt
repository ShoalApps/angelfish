@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.shoalapps.swordfish.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.data.SearchOptions

/** Choices are only sent when you press the button, so picking three things makes one search. */
@Composable
internal fun SearchFiltersSheet(current: SearchOptions, onDismiss: () -> Unit, onApply: (SearchOptions) -> Unit) {
    var chosen by remember { mutableStateOf(current) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Choices("Upload date", SearchOptions.UploadDate.entries, chosen.date, { it.label }) { chosen = chosen.copy(date = it) }
            Choices("Length", SearchOptions.Length.entries, chosen.length, { it.label }) { chosen = chosen.copy(length = it) }
            Choices("Order", SearchOptions.Order.entries, chosen.order, { it.label }) { chosen = chosen.copy(order = it) }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End)) {
                TextButton(onClick = { chosen = SearchOptions() }, enabled = chosen.active) { Text("Clear") }
                Button(onClick = { onApply(chosen) }) { Text("Show results") }
            }
        }
    }
}

@Composable
private fun <T> Choices(title: String, all: List<T>, chosen: T, label: (T) -> String, onChoose: (T) -> Unit) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        all.forEach { option ->
            FilterChip(
                selected = option == chosen,
                onClick = { onChoose(option) },
                label = { Text(label(option)) },
                shape = RoundedCornerShape(8.dp),
            )
        }
    }
}
