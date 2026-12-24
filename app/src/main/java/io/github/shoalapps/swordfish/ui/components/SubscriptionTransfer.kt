package io.github.shoalapps.swordfish.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.BuildConfig
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.data.SubscriptionCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SubscriptionTransferActions(val busy: Boolean, val export: () -> Unit, val import: () -> Unit)

/** Subscription files through the system picker; no account, storage permission or persisted URI grant. */
@Composable
fun rememberSubscriptionTransfer(): SubscriptionTransferActions {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val codec = remember { SubscriptionCodec() }
    var busy by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }

    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val subs = AppGraph.store.subs.value
                    val bytes = withContext(Dispatchers.Default) {
                        codec.encode(subs, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
                    }
                    // Count what was really written, in case an address couldn't be exported.
                    val written = withContext(Dispatchers.Default) { codec.decode(bytes).subs.size }
                    withContext(Dispatchers.IO) {
                        resolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
                            ?: error("No output stream")
                    }
                    message = "Exported $written subscriptions. This file can be opened in NewPipe and similar apps." +
                        if (written < subs.size) "\nLeft out ${subs.size - written} that were not YouTube channels or were repeated." else ""
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: IllegalArgumentException) {
                    message = error.message ?: "Could not export subscriptions. Please try again."
                } catch (_: Exception) {
                    message = "Could not export subscriptions. Please try again."
                } finally { busy = false }
            }
        }
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val decoded = withContext(Dispatchers.IO) {
                        resolver.openInputStream(uri)?.use { codec.read(it) } ?: error("No input stream")
                    }
                    // Like other bulk imports, new channels arrive with their bell off, so nothing
                    // floods the notification shade. Existing subscriptions and bells are untouched.
                    val before = AppGraph.store.subs.value.size
                    AppGraph.store.mergeSubs(decoded.subs)
                    val added = AppGraph.store.subs.value.size - before
                    message = if (decoded.subs.isEmpty()) {
                        "No YouTube channels were found in this file.\nSkipped ${decoded.skipped} entries that were invalid or from other services."
                    } else {
                        "Imported $added subscriptions. Their notification bells are off.\n" +
                            "Left out ${decoded.subs.size - added} you already had and ${decoded.duplicates} repeated entries.\n" +
                            "Skipped ${decoded.skipped} entries that were invalid, from other services or over the limit."
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: IllegalArgumentException) {
                    message = error.message ?: "Could not import subscriptions. Please choose a subscription file."
                } catch (_: Exception) {
                    message = "Could not read this subscription file. Please try again."
                } finally { busy = false }
            }
        }
    }
    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("Subscription file") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } },
        )
    }
    return SubscriptionTransferActions(busy, export = {
        try { exportPicker.launch("cuttletube-subscriptions.json") }
        catch (_: Exception) { message = "Could not open the file picker. Please try again." }
    }, import = {
        // Providers label CSV files in all sorts of ways; the codec checks the content.
        try { importPicker.launch(arrayOf("application/json", "text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) }
        catch (_: Exception) { message = "Could not open the file picker. Please try again." }
    })
}
