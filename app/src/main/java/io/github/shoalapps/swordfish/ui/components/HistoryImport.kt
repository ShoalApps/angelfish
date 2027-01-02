package io.github.shoalapps.swordfish.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.WatchHistoryFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HistoryImport(val busy: Boolean, val start: () -> Unit)

/** Says where to get the file, then reads it through the system picker. Nothing in it leaves the phone. */
@Composable
fun rememberHistoryImport(): HistoryImport {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val found = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { WatchHistoryFile().read(it) } ?: error("No input stream")
                    }
                    message = if (found.videos.isEmpty()) "No watched videos were found in this file. Choose the watch history from Google Takeout."
                    else "Videos added to your history: ${AppGraph.store.importHistory(found)}"
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    message = "Couldn't read this file. Please try again."
                } finally { busy = false }
            }
        }
    }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text("Import YouTube history") },
        text = { Text("On takeout.google.com, choose only YouTube's history. Then pick the zip you get here, or the watch history file inside it. The newest 1000 videos are kept, and only on this phone.") },
        confirmButton = {
            TextButton(onClick = {
                asking = false
                // Providers label these files in all sorts of ways; the reader checks the content.
                try { picker.launch(arrayOf("*/*")) } catch (_: Exception) { message = "Could not open the file picker. Please try again." }
            }) { Text("Choose file") }
        },
        dismissButton = {
            TextButton(onClick = {
                runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://takeout.google.com/"))) }
            }) { Text("Open Takeout") }
        },
    )
    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("Import YouTube history") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
        )
    }
    return HistoryImport(busy) { asking = true }
}
