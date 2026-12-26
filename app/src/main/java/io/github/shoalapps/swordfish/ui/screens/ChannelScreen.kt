@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)

package io.github.shoalapps.swordfish.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.ChannelDetails
import io.github.shoalapps.swordfish.data.ChannelPage
import io.github.shoalapps.swordfish.data.ChannelSource
import io.github.shoalapps.swordfish.data.ChannelTab
import io.github.shoalapps.swordfish.data.FeedFilter
import io.github.shoalapps.swordfish.data.PlaylistItem
import io.github.shoalapps.swordfish.data.Sub
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.formatCount
import io.github.shoalapps.swordfish.player.NetworkInfo
import io.github.shoalapps.swordfish.ui.components.CenterLoading
import io.github.shoalapps.swordfish.ui.components.ChannelGroups
import io.github.shoalapps.swordfish.ui.components.ChannelSubscribe
import io.github.shoalapps.swordfish.ui.components.EmptyState
import io.github.shoalapps.swordfish.ui.components.ErrorState
import io.github.shoalapps.swordfish.ui.components.LocalBottomPadding
import io.github.shoalapps.swordfish.ui.components.ShortCard
import io.github.shoalapps.swordfish.ui.components.SkeletonCards
import io.github.shoalapps.swordfish.ui.components.VideoCard
import io.github.shoalapps.swordfish.ui.components.VideoRow
import io.github.shoalapps.swordfish.ui.components.feedColumns
import io.github.shoalapps.swordfish.ui.components.listPadding
import io.github.shoalapps.swordfish.ui.components.rememberCachedListState
import io.github.shoalapps.swordfish.ui.components.videoGrid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page

/** What one tab of a channel has loaded. Each keeps its own, so going back to a tab is instant. */
class ChannelTabState {
    var videos by mutableStateOf<List<VideoItem>>(emptyList())
        internal set
    var playlists by mutableStateOf<List<PlaylistItem>>(emptyList())
        internal set
    var loading by mutableStateOf(false)
        internal set
    var loadingMore by mutableStateOf(false)
        internal set
    var error by mutableStateOf<String?>(null)
        internal set
    internal var loaded = false
    internal var next: Page? = null
    val size get() = videos.size + playlists.size
}

class ChannelViewModel(private val url: String, private val source: ChannelSource = AppGraph.repo) : ViewModel() {
    var details by mutableStateOf<ChannelDetails?>(null)
        private set
    var tabs by mutableStateOf<List<ChannelTab>>(emptyList())
        private set
    var tab by mutableStateOf(ChannelTab.VIDEOS)
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private val states = ChannelTab.entries.associateWith { ChannelTabState() }
    /** What the channel is being searched for, or null when its tabs show. */
    var query by mutableStateOf<String?>(null)
        private set
    private var found by mutableStateOf(ChannelTabState())
    val state get() = if (query != null) found else states.getValue(tab)

    init { load() }

    fun load() {
        loading = true; error = null
        viewModelScope.launch {
            try {
                if (NetworkInfo.offline()) return@launch showDownloads()
                val d = source.channel(url)
                val settings = AppGraph.store.settings.value
                details = d
                tabs = ChannelTab.entries.filter {
                    it in d.tabs && !(it == ChannelTab.SHORTS && settings.shortsDisabled) && !(it == ChannelTab.LIVE && settings.hideLive)
                }
                tabs.firstOrNull()?.let(::select)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = NetworkInfo.friendlyError(e)
            } finally {
                loading = false
            }
        }
    }

    private fun showDownloads() {
        val saved = FeedFilter.apply(AppGraph.offline.videos.value.filter {
            it.complete && it.video.channelUrl == url
        }.map { it.video }, hideChannels = false)
        val first = saved.firstOrNull()
        details = ChannelDetails(url, first?.channelName ?: "Downloaded channel",
            first?.channelAvatar, null, -1, "Downloaded videos available offline", emptyMap())
        states.getValue(ChannelTab.VIDEOS).videos = saved
    }

    fun select(chosen: ChannelTab) {
        tab = chosen
        if (!state.loaded && !state.loading) loadTab()
    }

    /** Looks inside the channel. The tabs keep what they have for afterwards. */
    fun search(text: String) {
        val q = text.trim()
        if (q.isEmpty() || details == null) return
        query = q
        found = ChannelTabState()
        loadTab()
    }

    fun endSearch() { query = null }

    /** Asks for what's on screen now: a page of the search, or of the open tab. */
    private fun fetcher(): (suspend (Page?) -> ChannelPage)? {
        val d = details ?: return null
        val q = query
        val chosen = tab
        return { page -> if (q != null) source.channelSearch(d, q, page) else source.channelTab(d, chosen, page) }
    }

    fun loadTab() {
        val fetch = fetcher() ?: return
        val into = state
        into.loading = true; into.error = null
        viewModelScope.launch {
            try {
                val page = fetch(null)
                into.videos = page.videos.distinctBy { it.id }
                into.playlists = page.playlists.distinctBy { it.id }
                into.next = page.next
                into.loaded = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                into.error = NetworkInfo.friendlyError(e)
            } finally {
                into.loading = false
            }
        }
    }

    fun loadMore() {
        val fetch = fetcher() ?: return
        val into = state
        val page = into.next ?: return
        if (into.loadingMore) return
        into.loadingMore = true
        viewModelScope.launch {
            runCatching { fetch(page) }.onSuccess { more ->
                into.videos = (into.videos + more.videos).distinctBy { it.id }
                into.playlists = (into.playlists + more.playlists).distinctBy { it.id }
                into.next = more.next
            }
            into.loadingMore = false
        }
    }
}

@Composable
fun ChannelScreen(
    url: String,
    onBack: () -> Unit,
    onVideo: (VideoItem) -> Unit,
    onShorts: (VideoItem, List<VideoItem>) -> Unit,
    onPlaylist: (String) -> Unit,
    vm: ChannelViewModel = viewModel(key = url) { ChannelViewModel(url) },
) {
    val columns = feedColumns()
    val d = vm.details
    val state = vm.state
    val listState = rememberCachedListState()
    val scope = rememberCoroutineScope()
    val nearEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 4
        }
    }
    // Asks again after each page, for when one page doesn't fill the screen.
    LaunchedEffect(nearEnd, state, state.size) { if (nearEnd) vm.loadMore() }

    var typing by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    val stopSearch = { typing = false; text = ""; vm.endSearch() }
    BackHandler(typing) { stopSearch() }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = {
                    if (typing) ChannelSearchField(text, { text = it }) { vm.search(text); scope.launch { listState.scrollToItem(0) } }
                    else Text(d?.name ?: "", localise = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = { IconButton(onClick = { if (typing) stopSearch() else onBack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                // Downloads shown offline have no tabs, and nothing to search.
                actions = { if (!typing && vm.tabs.isNotEmpty()) IconButton(onClick = { typing = true }) { Icon(Icons.Rounded.Search, "Search this channel") } },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()),
            state = listState,
            contentPadding = listPadding(LocalBottomPadding.current),
        ) {
            if (d != null && vm.query == null) item(key = "header") { ChannelHeader(d) }
            if (vm.tabs.size > 1 && vm.query == null) stickyHeader(key = "tabs") {
                ChannelTabChips(vm.tabs, vm.tab) {
                    vm.select(it)
                    // A new tab starts at its top, without bringing the banner back.
                    if (listState.firstVisibleItemIndex >= 1) scope.launch { listState.scrollToItem(1) }
                }
            }
            when {
                vm.loading -> item { SkeletonCards() }
                vm.error != null -> item { ErrorState(vm.error!!, vm::load) }
                state.loading -> item { SkeletonCards() }
                state.error != null -> item { ErrorState(state.error!!, vm::loadTab) }
                state.size == 0 && vm.query != null -> item { EmptyState(Icons.Rounded.Search, "No matches", "Try other words.") }
                state.size == 0 -> item { EmptyState(Icons.Rounded.VideoLibrary, "Nothing here yet", "") }
                vm.query != null -> {
                    items(state.videos, key = { "found" + it.id }) { v -> VideoRow(v, { onVideo(v) }, Modifier.animateItem()) }
                    if (state.loadingMore) item { CenterLoading() }
                }
                else -> {
                    when (vm.tab) {
                        ChannelTab.SHORTS -> videoGrid(state.videos, columns * 2 + 1, keyPrefix = "short") { v, i, mod ->
                            ShortCard(v, mod.padding(bottom = 12.dp)) { onShorts(v, state.videos.drop(i + 1)) }
                        }
                        ChannelTab.PLAYLISTS -> items(state.playlists, key = { "list" + it.id }) { p ->
                            PlaylistRow(p, Modifier.animateItem()) { onPlaylist(p.id) }
                        }
                        else -> videoGrid(state.videos, columns, keyPrefix = vm.tab.name) { v, _, mod ->
                            VideoCard(v, { onVideo(v) }, null, mod, inGrid = columns > 1)
                        }
                    }
                    if (state.loadingMore) item { CenterLoading() }
                }
            }
        }
    }
}

@Composable
private fun ChannelSearchField(text: String, onChange: (String) -> Unit, onSearch: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    TextField(
        text,
        onChange,
        placeholder = { Text("Search this channel") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide(); onSearch() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("channelSearch"),
    )
}

@Composable
private fun ChannelHeader(d: ChannelDetails) {
    Column {
        if (d.banner != null) {
            AsyncImage(
                model = d.banner,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .fillMaxWidth()
                    .aspectRatio(4.2f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            io.github.shoalapps.common.expressive.CookieAvatar(d.avatar, 64.dp)
            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                Text(d.name, localise = false, style = MaterialTheme.typography.headlineSmall, maxLines = 2)
                if (d.subscribers >= 0) {
                    Text(
                        "${formatCount(d.subscribers)} subscribers",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (!d.description.isNullOrBlank()) ChannelDescription(d.description)
        val sub = Sub(d.url, d.name, d.avatar)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ChannelSubscribe(sub)
            ChannelGroups(sub)
        }
    }
}

/** Two lines of what the channel says about itself, or all of it once you tap. */
@Composable
private fun ChannelDescription(text: String) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(text) { mutableStateOf(false) }
    Text(
        // Closed, blank lines would use up the two there are.
        if (open) text.trim() else text.trim().replace(Regex("\\s+"), " "),
        localise = false,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = if (open) Int.MAX_VALUE else 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { open = !open }
            .padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun ChannelTabChips(tabs: List<ChannelTab>, selected: ChannelTab, onSelect: (ChannelTab) -> Unit) {
    LazyRow(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).testTag("channelTabs"),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(tabs, key = { it.name }) { t ->
            FilterChip(t == selected, { onSelect(t) }, { Text(t.label) }, shape = RoundedCornerShape(8.dp))
        }
    }
}

@Composable
private fun PlaylistRow(playlist: PlaylistItem, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(164.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            AsyncImage(playlist.thumbnail, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Icon(
                Icons.Rounded.VideoLibrary, null, tint = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(6.dp)).padding(4.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(playlist.title, localise = false, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (playlist.count >= 0) {
                Text("${playlist.count} videos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
