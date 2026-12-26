@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.shoalapps.swordfish.ui.screens

import io.github.shoalapps.common.expressive.*

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Scaffold
import io.github.shoalapps.common.ui.LocalisedText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.Entry
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.hides
import io.github.shoalapps.swordfish.ui.components.CenterLoading
import io.github.shoalapps.swordfish.ui.components.ChannelRow
import io.github.shoalapps.swordfish.ui.components.ErrorState
import io.github.shoalapps.swordfish.ui.components.LocalBottomPadding
import io.github.shoalapps.swordfish.ui.components.SkeletonCards
import io.github.shoalapps.swordfish.ui.components.VideoCard
import io.github.shoalapps.swordfish.ui.components.listPadding
import io.github.shoalapps.swordfish.ui.components.feedColumns
import io.github.shoalapps.swordfish.ui.components.videoGrid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page

// ---------------- Search ----------------

class SearchViewModel : ViewModel() {
    var query by mutableStateOf("")
        private set
    var suggestions by mutableStateOf<List<String>>(emptyList())
        private set
    var submitted by mutableStateOf<String?>(null)
        private set
    var results by mutableStateOf<List<Entry>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var moreError by mutableStateOf(false)
        private set
    /** "", "videos" or "channels" */
    var filter by mutableStateOf("")
        private set
    /** Upload date, length and order. Only videos have these, so choosing any shows videos. */
    var options by mutableStateOf(io.github.shoalapps.swordfish.data.SearchOptions())
        private set
    private var next: Page? = null
    private var suggestJob: Job? = null
    private var searchJob: Job? = null
    private var moreJob: Job? = null
    private var generation = 0

    init {
        // Hiding a channel drops it from loaded results straight away.
        viewModelScope.launch {
            AppGraph.store.hiddenChannels.collect { hidden -> results = results.filterNot { hidden.hides(it) } }
        }
    }

    fun chooseFilter(f: String) {
        if (f == filter) return
        filter = f
        if (f != "videos") options = io.github.shoalapps.swordfish.data.SearchOptions()
        submitted?.let { submit(it) }
    }

    fun chooseOptions(o: io.github.shoalapps.swordfish.data.SearchOptions) {
        if (o == options) return
        options = o
        if (o.active) filter = "videos"
        submitted?.let { submit(it) }
    }

    fun onQuery(q: String) {
        query = q
        submitted = null
        generation++
        searchJob?.cancel()
        moreJob?.cancel()
        loading = false; loadingMore = false; next = null
        suggestJob?.cancel()
        suggestions = emptyList()
        if (q.isBlank()) return
        if (io.github.shoalapps.swordfish.player.NetworkInfo.offline()) { suggestions = emptyList(); return }
        suggestJob = viewModelScope.launch {
            delay(200)
            val found = AppGraph.repo.suggestions(q)
            if (query == q && submitted == null) suggestions = found
        }
    }

    fun submit(q: String = query) {
        if (q.isBlank()) return
        query = q
        submitted = q
        AppGraph.store.addSearch(q)
        suggestJob?.cancel()
        generation++
        val request = generation
        val selectedFilter = filter
        searchJob?.cancel()
        moreJob?.cancel()
        loadingMore = false; moreError = false
        results = emptyList(); error = null; next = null; loading = true
        searchJob = viewModelScope.launch {
            try {
                if (io.github.shoalapps.swordfish.player.NetworkInfo.offline()) {
                    results = if (selectedFilter == "channels") emptyList() else io.github.shoalapps.swordfish.data.FeedFilter.apply(AppGraph.offline.videos.value.filter {
                        it.complete && (it.video.title.contains(q, true) || it.video.channelName.contains(q, true))
                    }.map { it.video }, turnedDown = false).map { io.github.shoalapps.swordfish.data.Entry.Video(it) }
                    return@launch
                }
                val page = AppGraph.repo.search(q, filter = selectedFilter, options = options)
                if (request != generation) return@launch
                results = io.github.shoalapps.swordfish.data.FeedFilter.entries(page.items)
                next = page.next
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (request == generation) error = io.github.shoalapps.swordfish.player.NetworkInfo.friendlyError(e)
            } finally {
                if (request == generation) loading = false
            }
        }
    }

    fun loadMore() {
        val q = submitted ?: return
        val page = next ?: return
        if (loadingMore || loading) return
        val request = generation
        val selectedFilter = filter
        loadingMore = true; moreError = false
        moreJob = viewModelScope.launch {
            try {
                val result = AppGraph.repo.search(q, page, selectedFilter)
                if (request != generation) return@launch
                results = io.github.shoalapps.swordfish.data.FeedFilter.entries(results + result.items)
                next = result.next
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (request == generation) moreError = true
            } finally {
                if (request == generation) loadingMore = false
            }
        }
    }
}

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onVideo: (VideoItem) -> Unit,
    onChannel: (String) -> Unit,
    vm: SearchViewModel = viewModel(),
) {
    val focus = remember { FocusRequester() }
    val columns = feedColumns()
    val focusManager = LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // Typing flows from the field to the view model only. Copying back on every change could undo a
    // letter typed in between, so anything that replaces the text sets the field itself.
    val text = rememberTextFieldState(vm.query)
    fun replace(q: String) { text.setTextAndPlaceCursorAtEnd(q); vm.onQuery(q) }
    fun search(q: String) {
        if (q.isBlank()) return
        if (text.text.toString() != q) text.setTextAndPlaceCursorAtEnd(q)
        vm.submit(q)
        focusManager.clearFocus()
        keyboard?.hide()
    }
    LaunchedEffect(Unit) { if (vm.submitted == null) focus.requestFocus() }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            // Material 3's search bar field.
            val barState = androidx.compose.material3.rememberSearchBarState()
            LaunchedEffect(text) {
                snapshotFlow { text.text.toString() }.collect { if (it != vm.query) vm.onQuery(it) }
            }
            Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                androidx.compose.material3.SearchBarDefaults.InputField(
                    textFieldState = text,
                    searchBarState = barState,
                    onSearch = ::search,
                    placeholder = { Text("Search YouTube") },
                    leadingIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                    trailingIcon = {
                        if (vm.query.isNotEmpty()) {
                            IconButton(onClick = { replace(""); focus.requestFocus() }) { Icon(Icons.Rounded.Close, "Clear") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        },
    ) { pad ->
        AnimatedContent(
            targetState = vm.submitted == null,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()),
            label = "search",
        ) { typing ->
            if (typing) {
                val history by AppGraph.store.searches.collectAsState()
                LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(LocalBottomPadding.current)) {
                    // Recent searches show first, like the official app.
                    val recent = if (vm.query.isBlank()) history else history.filter { it.contains(vm.query.trim(), true) }.take(3)
                    items(recent, key = { "h:$it" }) { s ->
                        ListItem(
                            headlineContent = { Text(s, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingContent = { Icon(Icons.Rounded.History, null) },
                            trailingContent = {
                                IconButton(onClick = { AppGraph.store.removeSearch(s) }) { Icon(Icons.Rounded.Close, "Remove") }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { search(s) },
                        )
                    }
                    items(vm.suggestions.filterNot { it in recent }) { s ->
                        ListItem(
                            headlineContent = { Text(s, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingContent = { Icon(Icons.Rounded.Search, null) },
                            trailingContent = {
                                IconButton(onClick = { replace("$s ") }) { Icon(Icons.Rounded.NorthWest, "Fill") }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { search(s) },
                        )
                    }
                }
            } else {
                val listState = io.github.shoalapps.swordfish.ui.components.rememberCachedListState()
                LaunchedEffect(listState) {
                    snapshotFlow {
                        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        last >= listState.layoutInfo.totalItemsCount - 4
                    }.distinctUntilChanged().filter { it }.collect { vm.loadMore() }
                }
                var choosing by remember { mutableStateOf(false) }
                if (choosing) SearchFiltersSheet(vm.options, { choosing = false }) { choosing = false; vm.chooseOptions(it) }
                // Wide screens get a readable list (thumbnail beside the details), like the official tablet search.
                LazyColumn(
                    Modifier.fillMaxSize().then(if (columns > 1) Modifier.wrapContentWidth().widthIn(max = 1000.dp) else Modifier),
                    state = listState,
                    contentPadding = listPadding(LocalBottomPadding.current),
                ) {
                    item(key = "filters") {
                        androidx.compose.foundation.lazy.LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item(key = "options") {
                                androidx.compose.material3.FilterChip(
                                    selected = vm.options.active,
                                    onClick = { choosing = true },
                                    label = { Text("Filters") },
                                    leadingIcon = { Icon(Icons.Rounded.Tune, null, Modifier.size(18.dp)) },
                                    shape = RoundedCornerShape(8.dp),
                                )
                            }
                            items(listOf("" to "All", "videos" to "Videos", "channels" to "Channels")) { (key, label) ->
                                androidx.compose.material3.FilterChip(
                                    selected = vm.filter == key,
                                    onClick = { vm.chooseFilter(key) },
                                    label = { Text(label) },
                                    shape = RoundedCornerShape(8.dp),
                                )
                            }
                        }
                    }
                    when {
                        vm.loading -> item { SkeletonCards() }
                        vm.error != null -> item { ErrorState(vm.error!!, { vm.submit() }) }
                        vm.results.isEmpty() -> item {
                            Text(if (io.github.shoalapps.swordfish.player.NetworkInfo.offline()) "No downloaded videos match this search." else "No results found.", modifier = Modifier.padding(24.dp))
                        }
                        else -> {
                            var run = mutableListOf<VideoItem>()
                            val flush = {
                                val videos = run
                                if (videos.isNotEmpty()) {
                                    if (columns > 1) {
                                        videos.forEach { v ->
                                            item(key = "v" + v.id) {
                                                io.github.shoalapps.swordfish.ui.components.VideoRow(v, { onVideo(v) }, Modifier.animateItem(), large = true)
                                            }
                                        }
                                    } else {
                                        videoGrid(videos, 1, keyPrefix = "v") { v, _, mod -> VideoCard(v, { onVideo(v) }, onChannel, mod) }
                                    }
                                }
                                run = mutableListOf()
                            }
                            vm.results.forEach { e ->
                                when (e) {
                                    is Entry.Video -> run += e.item
                                    is Entry.Channel -> {
                                        flush()
                                        item(key = "c" + e.item.url) { ChannelRow(e.item) { onChannel(e.item.url) } }
                                    }
                                }
                            }
                            flush()
                            if (vm.loadingMore) item { CenterLoading() }
                            if (vm.moreError) item { ErrorState("Couldn't load more results.", vm::loadMore) }
                        }
                    }
                }
            }
        }
    }
}
