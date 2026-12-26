package io.github.shoalapps.swordfish.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.Backup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BackupActions(val busy: Boolean, val save: () -> Unit, val restore: () -> Unit)

/** Saves everything to a file the person chooses a place for, and brings such a file back. */
@Composable
fun rememberBackup(): BackupActions {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<Backup?>(null) }

    fun attempt(failure: String, work: suspend () -> Unit) {
        busy = true
        scope.launch {
            try { work() }
            catch (e: CancellationException) { throw e }
            catch (e: IllegalArgumentException) { message = e.message ?: failure }
            catch (_: Exception) { message = failure }
            finally { busy = false }
        }
    }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) attempt("Couldn't save the backup. Please try again.") {
            withContext(Dispatchers.IO) {
                val bytes = AppGraph.store.snapshot().encode()
                resolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: error("No output stream")
            }
            message = "Backup saved. It includes your watch history, so keep it somewhere private."
        }
    }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) attempt("Couldn't read this file. Please try again.") {
            found = withContext(Dispatchers.IO) { resolver.openInputStream(uri)?.use { Backup.read(it) } ?: error("No input stream") }
        }
    }
    found?.let { backup ->
        RestoreDialog(backup, onDismiss = { found = null }) {
            found = null
            AppGraph.store.restore(backup)
            message = "Everything in the backup is here now."
        }
    }
    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("Backup") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
        )
    }
    return BackupActions(busy, save = {
        val day = java.time.LocalDate.now()
        try { saver.launch("cuttletube-backup-$day.json") } catch (_: Exception) { message = "Could not open the file picker. Please try again." }
    }, restore = {
        try { opener.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }
        catch (_: Exception) { message = "Could not open the file picker. Please try again." }
    })
}

/** Says what a backup holds before anything changes. */
@Composable
fun RestoreDialog(backup: Backup, onDismiss: () -> Unit, onRestore: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restore this backup?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Subscriptions: ${backup.subs.size}")
                Text("Groups: ${backup.groups.size}")
                Text("Playlists: ${backup.playlists.size}")
                Text("Moments: ${backup.moments.size}")
                Text("Videos in history: ${backup.history.size}")
                Text("Your settings will be replaced. Everything else is added to what's already here.")
            }
        },
        confirmButton = { TextButton(onClick = onRestore) { Text("Restore") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
