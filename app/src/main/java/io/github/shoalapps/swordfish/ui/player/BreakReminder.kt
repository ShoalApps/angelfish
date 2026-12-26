package io.github.shoalapps.swordfish.ui.player

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.player.PlayerViewModel

/** Pauses the video and suggests a break, if you asked for that. It waits until you're looking at the app. */
@Composable
fun BreakReminder(vm: PlayerViewModel) {
    val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val minutes = vm.breakAfter ?: return
    if (!state.isAtLeast(Lifecycle.State.RESUMED)) return
    LaunchedEffect(Unit) { vm.player.pause() }
    AlertDialog(
        onDismissRequest = { vm.endBreakReminder(keepWatching = false) },
        icon = { Icon(Icons.Rounded.HourglassBottom, null) },
        title = { Text("Time for a break") },
        text = { Text("You've watched for $minutes minutes in a row. Stretch, have some water, or look out of a window.") },
        confirmButton = { TextButton(onClick = { vm.endBreakReminder(keepWatching = false) }) { Text("Take a break") } },
        dismissButton = { TextButton(onClick = { vm.endBreakReminder(keepWatching = true) }) { Text("Keep watching") } },
    )
}
