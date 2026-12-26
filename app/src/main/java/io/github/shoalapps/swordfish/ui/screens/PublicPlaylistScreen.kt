@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.shoalapps.swordfish.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.AppLanguage
import io.github.shoalapps.swordfish.data.ChannelSource
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.player.NetworkInfo
import io.github.shoalapps.swordfish.ui.components.CenterLoading
import io.github.shoalapps.swordfish.ui.components.EmptyState
import io.github.shoalapps.swordfish.ui.components.ErrorState
import io.github.shoalapps.swordfish.ui.components.LocalBottomPadding
import io.github.shoalapps.swordfish.ui.components.PlaylistDownloadButton
import io.github.shoalapps.swordfish.ui.components.SkeletonCards
import io.github.shoalapps.swordfish.ui.components.VideoRow
import io.github.shoalapps.swordfish.ui.components.listPadding
import io.github.shoalapps.swordfish.ui.components.rememberCachedListState
import io.github.shoalapps.swordfish.ui.components.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.schabi.newpipe.extractor.Page

/** A playlist anyone can open: a channel's own, or one from a link. */
class PublicPlaylistViewModel(private val id: String, private val source: ChannelSource = AppGraph.repo) : ViewModel() {
    var title by mutableStateOf("")
        private set
    var by by mutableStateOf("")
        private set
    var count by mutableStateOf(-1L)
        private set
    var videos by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var next: Page? = null
    private val paging = Mutex()

    init { load() }

    fun load() {
        loading = true; error = null
        viewModelScope.launch {
            try {
                val page = source.publicPlaylist(id)
                title = page.title; by = page.by; count = page.count
                videos = page.videos.distinctBy { it.id }
                next = page.next
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = NetworkInfo.friendlyError(e)
            } finally {
                loading = false
            }
        }
    }

    fun loadMore() {
        if (next == null || loadingMore) return
        viewModelScope.launch { runCatching { nextPage() } }
    }

    private suspend fun nextPage() = paging.withLock {
        val page = next ?: return@withLock
        loadingMore = true
        try {
            val more = source.publicPlaylist(id, page)
            videos = (videos + more.videos).distinctBy { it.id }
            next = more.next
        } finally {
            loadingMore = false
        }
    }

    /** Every video, not only the ones scrolled to; up to [MOST], as some lists never end. */
    suspend fun everything(): List<VideoItem> {
        while (next != null && videos.size < MOST) nextPage()
        return videos
    }

    companion object { const val MOST = 1_000 }
}

@Composable
fun PublicPlaylistScreen(
    id: String,
    onBack: () -> Unit,
    onPlay: (List<VideoItem>) -> Unit,
    vm: PublicPlaylistViewModel = viewModel(key = "list$id") { PublicPlaylistViewModel(id) },
) {
    val queue by AppGraph.store.queue.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberCachedListState()
    var working by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<List<VideoItem>?>(null) }
    val nearEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 4
        }
    }
    LaunchedEffect(nearEnd, vm.videos.size) { if (nearEnd) vm.loadMore() }

    // Choosing another video of the list that's already playing is not worth a question.
    val play: (List<VideoItem>) -> Unit = { items ->
        val own = vm.videos.mapTo(HashSet()) { it.id }
        if (items.isNotEmpty()) { if (queue.all { it.id in own }) onPlay(items) else pending = items }
    }
    val withEverything: ((List<VideoItem>) -> Unit) -> Unit = { use ->
        working = true
        scope.launch {
            try {
                use(vm.everything())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(context, NetworkInfo.friendlyError(e))
            } finally {
                working = false
            }
        }
    }
    pending?.let { items ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Replace queue?") },
            text = { Text("Your queued videos will be replaced by this playlist.") },
            confirmButton = { TextButton(onClick = { pending = null; onPlay(items) }) { Text("Replace") } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
        )
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(vm.title, localise = false, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()),
            state = listState,
            contentPadding = listPadding(LocalBottomPadding.current),
        ) {
            when {
                vm.loading -> item { SkeletonCards() }
                vm.error != null -> item { ErrorState(vm.error!!, vm::load) }
                vm.videos.isEmpty() -> item { EmptyState(Icons.Rounded.VideoLibrary, "Nothing here yet", "") }
                else -> {
                    item(key = "header") {
                        Column(Modifier.padding(bottom = 8.dp)) {
                            Text(vm.title, localise = false, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 16.dp))
                            if (vm.by.isNotBlank()) Text(vm.by, localise = false, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            if (vm.count >= 0) Text("${vm.count} videos", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
                            LazyRow(Modifier.padding(top = 8.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { Button(onClick = { withEverything { play(it) } }, enabled = !working) { Text("Play all") } }
                                item { OutlinedButton(onClick = { withEverything { play(it.shuffled()) } }, enabled = !working) { Text("Shuffle") } }
                                item { PlaylistDownloadButton(vm.videos, enabled = !working, everything = withEverything) }
                                item {
                                    OutlinedButton(onClick = {
                                        withEverything {
                                            AppGraph.store.savePlaylist(vm.title, it)
                                            toast(context, AppLanguage.translate("Saved to your playlists"))
                                        }
                                    }, enabled = !working) { Text("Save to this phone") }
                                }
                            }
                        }
                    }
                    itemsIndexed(vm.videos, key = { _, v -> v.id }) { i, v ->
                        VideoRow(v, { play(vm.videos.drop(i)) }, Modifier.animateItem())
                    }
                    if (vm.loadingMore) item { CenterLoading() }
                }
            }
        }
    }
}
