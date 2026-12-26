@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.shoalapps.swordfish.ui.screens

import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import io.github.shoalapps.common.ui.LocalisedIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import io.github.shoalapps.common.ui.LocalisedText as Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.MaterialShapes
import io.github.shoalapps.common.expressive.CookieAvatar
import io.github.shoalapps.common.expressive.ShapeIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.data.Entry
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.ui.components.Avatar
import io.github.shoalapps.swordfish.ui.components.EmptyState
import io.github.shoalapps.swordfish.ui.components.ErrorState
import io.github.shoalapps.swordfish.ui.components.LocalBottomPadding
import io.github.shoalapps.swordfish.ui.components.ShelfCard
import io.github.shoalapps.swordfish.ui.components.SkeletonCards
import io.github.shoalapps.swordfish.ui.components.VideoCard
import io.github.shoalapps.swordfish.ui.components.listPadding
import io.github.shoalapps.swordfish.ui.components.feedColumns
import io.github.shoalapps.swordfish.ui.components.videoGrid
import io.github.shoalapps.swordfish.ui.components.staggeredReveal
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.shoalapps.swordfish.data.FeedFilter
import io.github.shoalapps.swordfish.data.HomeCache
import io.github.shoalapps.swordfish.data.LearningTopics
import io.github.shoalapps.swordfish.data.Recommender
import io.github.shoalapps.swordfish.data.SubGroup
import io.github.shoalapps.swordfish.data.has
import io.github.shoalapps.swordfish.data.hides
import io.github.shoalapps.swordfish.data.members
import io.github.shoalapps.swordfish.data.videos
import io.github.shoalapps.swordfish.ui.TabReselect
import io.github.shoalapps.common.expressive.PolygonShape
import io.github.shoalapps.swordfish.ui.components.VideoRow
import io.github.shoalapps.swordfish.ui.components.rememberCachedListState
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// ---------------- Home ----------------

val homeChips = listOf("All", "Music", "Gaming", "Podcasts", "Live", "Films", "News", "Sport", "Tech", "Comedy")

/** Chips backed by YouTube's own charts rather than a search. */
private val chipKiosks = mapOf(
    "Music" to "trending_music",
    "Gaming" to "trending_gaming",
    "Podcasts" to "trending_podcasts_episodes",
    "Live" to "live",
    "Films" to "trending_movies_and_shows",
)

class HomeViewModel : ViewModel() {
    var chip by mutableStateOf("All")
        private set
    var items by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var shorts by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var generation by mutableStateOf(0)
        private set
    private var job: Job? = null
    private var loadedKey = feedKey()
    private var seed = kotlin.random.Random.nextInt(Int.MAX_VALUE)
    private var previous: List<VideoItem> = emptyList()

    /** More videos are on their way as you reach the end. */
    var loadingMore by mutableStateOf(false)
        private set
    var moreFailed by mutableStateOf(false)
        private set
    /** Fetches the next page; null once there's nothing more. */
    private var more by mutableStateOf<(suspend () -> List<VideoItem>)?>(null)
    val hasMore get() = more != null
    private var moreJob: Job? = null
    /** Shown briefly when a refresh fails: the videos already here stay. */
    var refreshError by mutableStateOf<String?>(null)
        private set
    private var loadedAtMs = 0L
    private var lastOnline: Boolean? = null
    /** The feed saved last time is only wanted once, when the app opens. */
    private var savedTried = false
    /** Whether Home is scrolled away from the top. */
    var scrolled = false

    /** Changes to any of these mean the feed must be rebuilt. */
    private fun feedKey(): String {
        val s = AppGraph.store.settings.value
        return listOf(AppGraph.store.signedIn, AppGraph.store.pageId.value, s.feedMode, s.learningTopics.sorted(), s.shortsDisabled).toString()
    }

    val learning get() = AppGraph.store.settings.value.feedMode == "learning"

    init {
        // Hiding a channel drops its videos from the loaded feed straight away.
        viewModelScope.launch {
            AppGraph.store.hiddenChannels.collect { hidden ->
                items = items.filterNot { hidden.hides(it) }
                shorts = shorts.filterNot { hidden.hides(it) }
            }
        }
    }

    fun chips(): List<String> =
        if (learning) listOf("All") + AppGraph.store.settings.value.learningTopics.mapNotNull { LearningTopics.of(it)?.label }
        else homeChips

    fun select(c: String) {
        if (c == chip && items.isNotEmpty()) return
        chip = c
        load()
    }

    fun refresh() { seed = (seed + 1) and Int.MAX_VALUE; load(pull = true) }

    /**
     * Home came back on screen. Like YouTube, it stays as you left it unless it's hours old;
     * only an empty feed or a change of connection loads it again.
     */
    fun onShown(online: Boolean) {
        val reconnected = lastOnline != null && lastOnline != online
        lastOnline = online
        val stale = loadedAtMs > 0 && System.currentTimeMillis() - loadedAtMs > STALE_MS
        when {
            items.isEmpty() -> if (!loading) load()
            reconnected || stale -> refresh()
        }
    }

    fun refreshErrorShown() { refreshError = null }

    fun loadMore() {
        val fetch = more ?: return
        if (loadingMore || loading || refreshing) return
        loadingMore = true
        moreFailed = false
        moreJob = viewModelScope.launch {
            try {
                // A page can be all videos you've filtered out, so look a little further before giving up.
                var added = emptyList<VideoItem>()
                var tries = 0
                while (added.isEmpty() && more != null && tries++ < 3) {
                    val have = items.map { it.id }.toSet()
                    added = FeedFilter.apply(fetch()).filterNot { it.id in have }
                }
                if (added.isEmpty()) more = null else items = items + added
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                moreFailed = true
            } finally {
                if (isActive) loadingMore = false
            }
        }
    }

    fun reloadIfChanged() {
        if (loadedKey != feedKey()) { chip = "All"; load() }
    }

    private fun load(pull: Boolean = false) {
        job?.cancel()
        moreJob?.cancel()
        moreJob = null
        loadingMore = false; moreFailed = false
        // Everything shown so far, including pages added while scrolling.
        if (items.isNotEmpty()) previous = items
        loadedKey = feedKey()
        if (pull) refreshing = true else { loading = true; refreshing = false; items = emptyList() }
        error = null
        job = viewModelScope.launch {
            try {
                if (io.github.shoalapps.swordfish.player.NetworkInfo.offline()) {
                    items = FeedFilter.apply(AppGraph.offline.videos.value.filter { it.complete }.map { it.video })
                    shorts = emptyList()
                    more = null
                    return@launch
                }
                val fromLastTime = !pull && showSaved()
                val s = AppGraph.store.settings.value
                val wantShorts = !s.shortsDisabled && !s.hideShortsShelf && !learning && chip == "All" && io.github.shoalapps.swordfish.data.NetworkPolicy.backgroundAllowed()
                val shortsJob = if (wantShorts && !AppGraph.store.signedIn) {
                    async { runCatching { AppGraph.repo.shorts(AppGraph.store.subs.value) }.getOrDefault(emptyList()) }
                } else null
                var list: List<VideoItem> = emptyList()
                next = null
                inOrder = false
                // The phone's connection can take a moment after launch, so retry a couple of times.
                for (attempt in 0..2) {
                    try {
                        list = when {
                            learning && chip == "All" -> AppGraph.repo.learningFeed(s.learningTopics, seed)
                            learning -> LearningTopics.all.firstOrNull { it.label == chip }?.let { AppGraph.repo.topicFeed(it.key) } ?: emptyList()
                            chip == "All" -> allFeed(wantShorts)
                            chip in chipKiosks -> AppGraph.repo.kiosk(chipKiosks.getValue(chip)).ifEmpty { search(chip) }
                            else -> search(chip)
                        }
                        break
                    } catch (e: java.io.IOException) {
                        if (attempt == 2) throw e
                        delay(2500L * (attempt + 1))
                    }
                }
                // Recommendations arrive in the order they're meant to be seen; charts and searches are mixed.
                val filtered = FeedFilter.apply(list)
                val fresh = if (inOrder) filtered else io.github.shoalapps.swordfish.data.FreshFeed.order(filtered, previous, seed)
                val follow = fromLastTime && (scrolled || fresh.isEmpty())
                items = HomeCache.merge(items, fresh, follow)
                more = next
                loadedAtMs = System.currentTimeMillis()
                previous = items
                // Preload the first few videos so tapping them starts instantly.
                AppGraph.scope.launch { AppGraph.repo.prefetch(fresh.take(io.github.shoalapps.swordfish.player.NetworkPace.preloadCount()).map { it.id }) }
                shortsJob?.let { shorts = FeedFilter.apply(it.await()).take(12) }
                if (!wantShorts) shorts = emptyList()
                if (!follow) generation++
                if (chip == "All" && fresh.isNotEmpty()) {
                    val key = loadedKey.hashCode()
                    val shelf = shorts
                    AppGraph.scope.launch { HomeCache.write(key, fresh, shelf) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = io.github.shoalapps.swordfish.player.NetworkInfo.friendlyError(e)
                if (items.isEmpty()) error = message else refreshError = message
            } finally {
                // Cancelled means a newer load has taken over.
                if (isActive) { loading = false; refreshing = false }
                io.github.shoalapps.swordfish.ui.StartupState.homeReady = true
            }
        }
    }

    /** Puts up the feed from last time while the new one loads. False if there's none to show. */
    private suspend fun showSaved(): Boolean {
        if (savedTried || chip != "All") return false
        savedTried = true
        val key = loadedKey.hashCode()
        val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { HomeCache.read(key) } ?: return false
        val videos = FeedFilter.apply(saved.videos)
        if (videos.isEmpty()) return false
        items = videos
        previous = videos
        if (!AppGraph.store.settings.value.hideShortsShelf) shorts = FeedFilter.apply(saved.shorts)
        loading = false
        refreshing = true
        io.github.shoalapps.swordfish.ui.StartupState.homeReady = true
        return true
    }

    private suspend fun allFeed(wantShorts: Boolean): List<VideoItem> {
        if (AppGraph.store.signedIn) {
            val feed = runCatching { AppGraph.account.home() }.getOrNull()
            if (feed != null && feed.videos.isNotEmpty()) {
                if (wantShorts) shorts = FeedFilter.apply(feed.shorts).take(12)
                inOrder = true
                var token = feed.next
                if (token != null) next = {
                    val page = token?.let { AppGraph.account.homeMore(it) }
                    token = page?.next
                    page?.videos.orEmpty()
                }
                return feed.videos
            }
        }
        return recommended()
    }

    /** Signed-out Home: suggestions from what you've watched, with your subscriptions and a few charts. */
    private suspend fun recommended(): List<VideoItem> = coroutineScope {
        val subs = AppGraph.store.subs.value
        val history = if (io.github.shoalapps.swordfish.data.NetworkPolicy.savingData()) emptyList() else AppGraph.store.history.value
        val turnedDown = AppGraph.store.turnedDown.value
        // Something watched and then turned down isn't what to go looking for more of.
        val liked = history.filterNot { turnedDown.has(it) }
        val seeds = Recommender.seeds(liked, seed)
        if (seeds.isEmpty()) return@coroutineScope AppGraph.repo.discoverFeed(subs).ifEmpty { search("popular videos") }
        val suggested = async { AppGraph.repo.suggestedFrom(seeds) }
        val following = async { if (subs.isEmpty()) emptyList() else runCatching { AppGraph.repo.feed(subs).take(30) }.getOrDefault(emptyList()) }
        val popular = async { AppGraph.repo.discoverFeed(emptyList()) }
        val watched = history.map { it.id }.toSet()
        // Refreshing leads with videos you weren't just shown.
        val shown = previous.map { it.id }.toSet()
        val charts = popular.await()
        val first = Recommender.mix(suggested.await(), following.await(), charts.take(12), watched, shown, turnedDown)
        inOrder = true
        val used = seeds.map { it.id }.toMutableSet()
        var page = 1
        next = {
            val extra = Recommender.seeds(liked, seed + page, used)
            used += extra.map { it.id }
            Recommender.mix(AppGraph.repo.suggestedFrom(extra), emptyList(), charts.drop(12 * page++).take(12), watched, shown, AppGraph.store.turnedDown.value)
        }
        first.ifEmpty { charts }
    }

    private suspend fun search(q: String): List<VideoItem> {
        val first = AppGraph.repo.search(q)
        var page = first.next
        if (page != null) next = {
            val result = page?.let { AppGraph.repo.search(q, it) }
            page = result?.next
            result?.items.orEmpty().videos()
        }
        return first.items.videos()
    }

    private fun List<Entry>.videos() = filterIsInstance<Entry.Video>().map { it.item }.filterNot { it.isShort }

    /** Set while a feed loads: how to get its next page, and whether its order should be kept. */
    private var next: (suspend () -> List<VideoItem>)? = null
    private var inOrder = false

    private companion object {
        const val STALE_MS = 3 * 3600_000L
    }
}

@Composable
fun HomeScreen(
    onVideo: (VideoItem) -> Unit,
    onChannel: (String) -> Unit,
    onSearch: () -> Unit,
    onNotifications: () -> Unit,
    onShorts: (VideoItem) -> Unit,
    vm: HomeViewModel = viewModel(),
) {
    val cookie by AppGraph.store.cookie.collectAsState()
    val pageId by AppGraph.store.pageId.collectAsState()
    val settings by AppGraph.store.settings.collectAsState()
    val watchPositions by AppGraph.store.watchPositions.collectAsState()
    val continuing = io.github.shoalapps.swordfish.data.WatchPositions(watchPositions).continuing
    LaunchedEffect(cookie, pageId, settings.feedMode, settings.learningTopics, settings.shortsDisabled) { vm.reloadIfChanged() }
    // Back online after a failed load: try again without making the user tap.
    val online by AppGraph.online.collectAsState()
    LaunchedEffect(online) { vm.onShown(online) }
    var showFeedSheet by remember { mutableStateOf(false) }
    val columns = feedColumns()
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val listState = rememberCachedListState()
    LaunchedEffect(listState) { androidx.compose.runtime.snapshotFlow { listState.canScrollBackward }.collect { vm.scrolled = it } }
    // Like YouTube: tapping Home again goes to the top, and once there it refreshes.
    LaunchedEffect(Unit) {
        TabReselect.taps.collect { route ->
            if (route == "home") { if (listState.canScrollBackward) listState.animateScrollToItem(0) else vm.refresh() }
        }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(vm.refreshError) {
        vm.refreshError?.let { io.github.shoalapps.swordfish.ui.components.toast(context, it); vm.refreshErrorShown() }
    }
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                scrollBehavior = scroll,
                title = { AppLogo() },
                actions = {
                    IconButton(onClick = onNotifications) { Icon(Icons.Outlined.Notifications, "Notifications") }
                    IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, "Search") }
                },
            )
        },
    ) { pad ->
        val ptr = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = vm.refreshing,
            onRefresh = vm::refresh,
            state = ptr,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(state = ptr, isRefreshing = vm.refreshing, modifier = Modifier.align(Alignment.TopCenter))
            },
            modifier = Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()),
        ) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = listPadding(LocalBottomPadding.current)) {
                item(key = "offline-status") { io.github.shoalapps.swordfish.ui.components.OfflineStatus() }
                if (settings.rememberWatchPositions && continuing.isNotEmpty()) item(key = "continue-watching") {
                    ContinueWatchingRow(continuing, onVideo)
                }
                item(key = "chips") {
                    Chips(vm.chips(), vm.chip, vm::select, onExplore = { showFeedSheet = true }, learning = vm.learning)
                }
                when {
                    vm.loading -> item(key = "loading") { SkeletonCards() }
                    vm.error != null -> item(key = "error") { ErrorState(vm.error!!, vm::refresh) }
                    vm.items.isEmpty() -> item(key = "empty") {
                        EmptyState(Icons.Rounded.Search, "Nothing to show", "Try another topic, or pull down to refresh.")
                    }
                    else -> {
                        val gen = vm.generation
                        val cols = if (settings.compactFeed) 1 else columns
                        videoGrid(
                            vm.items,
                            cols,
                            keyPrefix = "$gen-",
                            // One Shorts shelf, after the second video (or the first row of a grid), like the official app.
                            between = { row ->
                                if (row == (if (cols > 1) 0 else 1) && vm.shorts.isNotEmpty()) {
                                    item(key = "$gen-shorts") { ShortsShelf(vm.shorts, onShorts) }
                                }
                            },
                        ) { v, _, mod ->
                            if (settings.compactFeed) VideoRow(v, { onVideo(v) }, mod, suggested = true)
                            else VideoCard(v, onClick = { onVideo(v) }, onChannel = onChannel, modifier = mod, inGrid = cols > 1, suggested = true)
                        }
                        if (vm.hasMore) item(key = "more") {
                            LaunchedEffect(vm.items.size, vm.refreshing) { vm.loadMore() }
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                if (vm.moreFailed) OutlinedButton(onClick = vm::loadMore) { Text("Try again") }
                                else androidx.compose.material3.LoadingIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
    if (showFeedSheet) FeedSheet { showFeedSheet = false }
}

/** Small expressive logo: the cuttlefish on the app's scalloped shape, and its name. */
@Composable
fun AppLogo() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val shape = remember { PolygonShape(MaterialShapes.Cookie9Sided) }
        Box(
            Modifier.size(30.dp).clip(shape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            // The launcher icon's cuttlefish, in one colour.
            Icon(androidx.compose.ui.res.painterResource(io.github.shoalapps.swordfish.R.drawable.ic_launcher_mono), null, Modifier.requiredSize(50.dp), tint = MaterialTheme.colorScheme.onPrimary)
        }
        Text(
            "CuttleTube",
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.5).sp,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
private fun Chips(chips: List<String>, selected: String, onSelect: (String) -> Unit, onExplore: () -> Unit, learning: Boolean) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item {
            Surface(
                onClick = onExplore,
                shape = RoundedCornerShape(8.dp),
                color = if (learning) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.height(32.dp),
            ) {
                Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (learning) Icons.Rounded.School else Icons.Outlined.Explore, "Choose feed", Modifier.size(18.dp))
                    if (learning) Text("Learning", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
        items(chips) { c ->
            FilterChip(
                selected = c == selected,
                onClick = { onSelect(c) },
                label = { Text(c) },
                shape = RoundedCornerShape(8.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.inverseSurface,
                    selectedLabelColor = MaterialTheme.colorScheme.inverseOnSurface,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                border = null,
            )
        }
    }
}

/** Horizontal row of tall Shorts thumbnails. */
@Composable
private fun ShortsShelf(shorts: List<VideoItem>, onOpen: (VideoItem) -> Unit) {
    Column(Modifier.padding(bottom = 16.dp)) {
        Row(Modifier.padding(start = 12.dp, top = 4.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.VideoLibrary, null, tint = MaterialTheme.colorScheme.primary)
            Text("Shorts", style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(start = 8.dp))
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(shorts, key = { it.id }) { s ->
                io.github.shoalapps.swordfish.ui.components.ShortCard(s, Modifier.width(168.dp)) { onOpen(s) }
            }
        }
    }
}

/** Quick switch between the normal feed and the Learning feed, with topic picks. */
@Composable
private fun FeedSheet(onDismiss: () -> Unit) {
    val s by AppGraph.store.settings.collectAsState()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text("Your feed", style = MaterialTheme.typography.titleLargeEmphasized)
            Spacer(Modifier.height(12.dp))
            val modes = listOf("recommended" to "Recommended", "learning" to "Learning")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { i, (key, label) ->
                    SegmentedButton(
                        selected = s.feedMode == key,
                        onClick = { AppGraph.store.updateSettings { it.copy(feedMode = key) } },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                    ) { Text(label) }
                }
            }
            AnimatedVisibility(s.feedMode == "learning") {
                Column {
                    Text(
                        "Topics",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                    )
                    TopicPicker(s.learningTopics) { t -> AppGraph.store.updateSettings { it.copy(learningTopics = t) } }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopicPicker(selected: Set<String>, onChange: (Set<String>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LearningTopics.all.forEach { t ->
            val on = t.key in selected
            FilterChip(
                selected = on,
                onClick = {
                    val next = if (on) selected - t.key else selected + t.key
                    if (next.isNotEmpty()) onChange(next)
                },
                label = { Text(t.label) },
                leadingIcon = if (on) ({ Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) }) else null,
            )
        }
    }
}

// ---------------- Subscriptions ----------------

class SubsViewModel : ViewModel() {
    var items by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var loadedFor: Int = -1
    private var job: Job? = null

    /** The open group, by id; null shows every subscription. */
    var group by mutableStateOf<String?>(null)
    var groupItems by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var groupLoading by mutableStateOf(false)
        private set
    private var groupJob: Job? = null

    /** Shows what the feed has straight away, then adds each member's own uploads. */
    fun loadGroup(g: SubGroup?) {
        groupJob?.cancel()
        groupItems = g?.videos(items, emptyList()).orEmpty()
        groupLoading = false
        // Signed out, the feed is already made of every channel's uploads.
        if (g == null || !AppGraph.store.signedIn || io.github.shoalapps.swordfish.player.NetworkInfo.offline()) return
        groupLoading = true
        groupJob = viewModelScope.launch {
            val uploads = AppGraph.repo.feed(g.members(AppGraph.store.subs.value))
            groupItems = FeedFilter.apply(g.videos(items, uploads))
            groupLoading = false
        }
    }

    init {
        viewModelScope.launch {
            AppGraph.store.hiddenChannels.collect { hidden -> items = items.filterNot { hidden.hides(it) } }
        }
    }

    fun loadIfNeeded() {
        val key = AppGraph.store.subs.value.hashCode() * 31 + AppGraph.store.signedIn.hashCode()
        if (key != loadedFor) load(false)
    }

    fun load(pull: Boolean) {
        val subs = AppGraph.store.subs.value
        loadedFor = subs.hashCode() * 31 + AppGraph.store.signedIn.hashCode()
        if (pull) refreshing = true else loading = true
        error = null
        job?.cancel()
        job = viewModelScope.launch {
            try {
                if (io.github.shoalapps.swordfish.player.NetworkInfo.offline()) {
                    val urls = subs.map { it.url }.toSet()
                    items = FeedFilter.apply(AppGraph.offline.videos.value.filter { it.complete && it.video.channelUrl in urls }.map { it.video })
                    return@launch
                }
                val fromAccount = if (AppGraph.store.signedIn) {
                    runCatching { AppGraph.account.subscriptionFeed() }.getOrDefault(emptyList())
                } else emptyList()
                val list = fromAccount.ifEmpty { if (subs.isEmpty()) emptyList() else AppGraph.repo.feed(subs) }
                items = FeedFilter.apply(list)
                AppGraph.offline.subscriptions(items)
                // Every channel failing at once means the connection is the problem, not the channels.
                if (items.isEmpty() && subs.isNotEmpty() && io.github.shoalapps.swordfish.player.NetworkInfo.offline()) {
                    error = io.github.shoalapps.swordfish.player.NetworkInfo.friendlyError(java.net.UnknownHostException())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = io.github.shoalapps.swordfish.player.NetworkInfo.friendlyError(e)
            } finally {
                loading = false
                refreshing = false
            }
        }
    }
}

@Composable
fun SubscriptionsScreen(
    onVideo: (VideoItem) -> Unit,
    onChannel: (String) -> Unit,
    onShorts: (VideoItem) -> Unit = {},
    vm: SubsViewModel = viewModel(),
) {
    val subs by AppGraph.store.subs.collectAsState()
    val cookie by AppGraph.store.cookie.collectAsState()
    LaunchedEffect(subs, cookie) { vm.loadIfNeeded() }
    val groups by AppGraph.store.subGroups.collectAsState()
    val group = groups.firstOrNull { it.id == vm.group }
    LaunchedEffect(group, vm.items) { vm.loadGroup(group) }
    var editing by remember { mutableStateOf<SubGroup?>(null) }
    var creating by remember { mutableStateOf(false) }
    if (creating || editing != null) io.github.shoalapps.swordfish.ui.components.SubGroupEditor(
        editing,
        subs,
        onDismiss = { creating = false; editing = null },
        onSave = { name, channels ->
            val saved = SubGroup(editing?.id ?: java.util.UUID.randomUUID().toString(), name, channels)
            AppGraph.store.saveSubGroup(saved)
            vm.group = saved.id
            creating = false; editing = null
        },
        onDelete = {
            editing?.let { AppGraph.store.deleteSubGroup(it.id) }
            vm.group = null
            creating = false; editing = null
        },
    )
    val columns = feedColumns()
    val online by AppGraph.online.collectAsState()
    LaunchedEffect(online) { vm.load(false) }
    // Outside the list, so the result dialog survives the empty state going away.
    val transfer = io.github.shoalapps.swordfish.ui.components.rememberSubscriptionTransfer()
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val listState = rememberCachedListState()
    LaunchedEffect(Unit) {
        TabReselect.taps.collect { route ->
            if (route == "subs") { if (listState.canScrollBackward) listState.animateScrollToItem(0) else vm.load(true) }
        }
    }
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        topBar = { TopAppBar(title = { Text("Subscriptions") }, scrollBehavior = scroll) },
    ) { pad ->
        val ptr = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = vm.refreshing,
            onRefresh = { vm.load(true) },
            state = ptr,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = ptr,
                    isRefreshing = vm.refreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
            modifier = Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()),
        ) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = listPadding(LocalBottomPadding.current)) {
                if (subs.isEmpty() && !AppGraph.store.signedIn) {
                    item {
                        EmptyState(
                            Icons.Rounded.Subscriptions,
                            "No subscriptions yet",
                            "Sign in from the You tab, or search for creators and tap Subscribe.",
                        ) {
                            OutlinedButton(onClick = { transfer.import() }, enabled = !transfer.busy) { Text("Import subscriptions") }
                        }
                    }
                    return@LazyColumn
                }
                if (!AppGraph.store.settings.value.hideSubsAvatars) item(key = "avatars") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(group?.members(subs) ?: subs, key = { it.url }) { s ->
                            Column(
                                Modifier.width(64.dp).clickable { onChannel(s.url) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Avatar(s.avatar, 56.dp)
                                Text(
                                    s.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
                if (subs.isNotEmpty()) item(key = "groups") {
                    io.github.shoalapps.swordfish.ui.components.SubGroupChips(groups, group, { vm.group = it?.id }, { editing = it }) { creating = true }
                }
                val shown = if (group == null) vm.items else vm.groupItems
                if (vm.loading || (shown.isEmpty() && group != null && vm.groupLoading)) item(key = "loading") { SkeletonCards() }
                else if (vm.error != null) item(key = "error") { ErrorState(vm.error!!, { vm.load(false) }) }
                else if (shown.isEmpty()) item(key = "empty") {
                    EmptyState(Icons.Rounded.Subscriptions, "No new videos", "Pull down to check again.")
                }
                else {
                    // Shorts go in their own row, as on Home, rather than as tall thumbnails in the grid.
                    val (shorts, videos) = shown.partition { it.isShort }
                    val s = AppGraph.store.settings.value
                    if (shorts.isNotEmpty() && !s.shortsDisabled && !s.hideShortsShelf) {
                        item(key = "shorts") { ShortsShelf(shorts.take(20), onShorts) }
                    }
                    videoGrid(videos, columns) { v, _, mod ->
                        VideoCard(v, onClick = { onVideo(v) }, onChannel = onChannel, modifier = mod, inGrid = columns > 1)
                    }
                }
            }
        }
    }
}

// ---------------- You ----------------

class YouViewModel : ViewModel() {
    var liked by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var watchLater by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var ytHistory by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    private var loadedFor: String? = "none"

    fun load() {
        val cookie = AppGraph.store.cookie.value
        if (cookie == loadedFor) return
        loadedFor = cookie
        if (!AppGraph.store.signedIn) {
            liked = emptyList(); watchLater = emptyList(); ytHistory = emptyList()
            return
        }
        viewModelScope.launch { ytHistory = runCatching { AppGraph.account.history() }.getOrDefault(emptyList()) }
        viewModelScope.launch { liked = runCatching { AppGraph.account.likedVideos() }.getOrDefault(emptyList()) }
        viewModelScope.launch { watchLater = runCatching { AppGraph.account.watchLater() }.getOrDefault(emptyList()) }
    }
}

@Composable
fun YouScreen(
    onVideo: (VideoItem) -> Unit,
    onSettings: () -> Unit,
    onSignIn: () -> Unit,
    onPlaylist: (String) -> Unit,
    onSwitchChannel: () -> Unit,
    onAbout: () -> Unit,
    onLocalPlaylist: (String) -> Unit = {},
    onMoments: () -> Unit = {},
    onWatchTime: () -> Unit = {},
    onHistory: () -> Unit = {},
    vm: YouViewModel = viewModel(),
) {
    val account by AppGraph.store.account.collectAsState()
    val cookie by AppGraph.store.cookie.collectAsState()
    val localHistory by AppGraph.store.history.collectAsState()
    val localPlaylists by AppGraph.store.playlists.collectAsState()
    val transfer = io.github.shoalapps.swordfish.ui.components.rememberPlaylistTransfer()
    var newPlaylist by remember { mutableStateOf(false) }
    if (newPlaylist) io.github.shoalapps.swordfish.ui.components.PlaylistNameDialog(
        onDismiss = { newPlaylist = false },
        onSave = { name ->
            newPlaylist = false
            AppGraph.store.createPlaylist(name)?.let(onLocalPlaylist)
        },
    )
    LaunchedEffect(cookie) { vm.load() }
    val signedIn = cookie?.contains("SAPISID") == true
    val online by AppGraph.online.collectAsState()
    val downloads by AppGraph.offline.videos.collectAsState()
    val sourceHistory = if (signedIn && vm.ytHistory.isNotEmpty()) vm.ytHistory else localHistory
    val downloadedIds = downloads.filter { it.complete }.map { it.video.id }.toSet()
    val history = if (online) sourceHistory else sourceHistory.filter { it.id in downloadedIds }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { },
                actions = { IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "Settings") } },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()).testTag("you-list"),
            contentPadding = listPadding(LocalBottomPadding.current),
        ) {
            item(key = "header") {
                if (signedIn) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CookieAvatar(account?.avatar, 80.dp)
                        Column(Modifier.padding(start = 16.dp).weight(1f)) {
                            Text(account?.name ?: "Signed in", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            account?.handle?.let {
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = onSwitchChannel, contentPadding = PaddingValues(0.dp)) {
                                Text("Switch channel")
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ShapeIcon(Icons.Rounded.AccountCircle, 112.dp, MaterialShapes.Clover8Leaf, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("Enjoy your favourite videos", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
                        Text(
                            "Sign in to see your feed, subscriptions, likes and Watch later.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                        )
                        Button(onClick = onSignIn) { Text("Sign in") }
                    }
                }
            }

            item(key = "offline-status") { io.github.shoalapps.swordfish.ui.components.OfflineStatus() }
            item(key = "downloads") { io.github.shoalapps.swordfish.ui.components.Downloads(onVideo) }

            item(key = "history-head") {
                // Always offered: the screen also holds the Pause history switch.
                SectionHeader("History", "See all", onHistory)
            }
            item(key = "history") {
                if (history.isEmpty()) {
                    Text(
                        "Videos you watch will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                } else {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(history.take(30), key = { "h" + it.id }) { v -> ShelfCard(v) { onVideo(v) } }
                    }
                }
            }

            item(key = "moments") {
                val moments by AppGraph.store.moments.collectAsState()
                ListItem(
                    headlineContent = { Text("Moments") },
                    supportingContent = { Text(if (moments.isEmpty()) "Points in videos you marked, with notes" else "Saved: ${moments.size}") },
                    leadingContent = { Icon(Icons.Rounded.BookmarkBorder, null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.padding(top = 12.dp).clickable(onClick = onMoments),
                )
                ListItem(
                    headlineContent = { Text("Time watched") },
                    supportingContent = { Text("Your week, and reminders to take a break") },
                    leadingContent = { Icon(Icons.Rounded.HourglassBottom, null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable(onClick = onWatchTime),
                )
            }
            item(key = "local-pl-head") { SectionHeader("Playlists", "New playlist") { newPlaylist = true } }
            item(key = "local-pl-note") {
                Text("Saved on this phone", modifier = Modifier.padding(horizontal = 16.dp))
            }
            item(key = "local-pl-files") {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { OutlinedButton(onClick = { transfer.import() }, enabled = !transfer.busy) { Text("Import playlists") } }
                    item { OutlinedButton(onClick = { transfer.export(localPlaylists.map { it.id }) },
                        enabled = !transfer.busy && localPlaylists.isNotEmpty()) { Text("Export all playlists") } }
                }
            }
            items(localPlaylists, key = { "local-pl-${it.id}" }) { playlist ->
                ListItem(
                    headlineContent = { Text(playlist.name, localise = false) },
                    supportingContent = { Text("${playlist.items.size} videos") },
                    leadingContent = { Icon(Icons.Rounded.VideoLibrary, null) },
                    modifier = Modifier.clickable { onLocalPlaylist(playlist.id) },
                )
            }
            if (signedIn) {
                item(key = "pl-head") { SectionHeader("YouTube playlists", null) {} }
                item(key = "pl") {
                    Column {
                        PlaylistEntry(Icons.Rounded.WatchLater, "Watch later", vm.watchLater.size) { onPlaylist("VLWL") }
                        PlaylistEntry(Icons.Rounded.ThumbUp, "Liked videos", vm.liked.size) { onPlaylist("VLLL") }
                    }
                }
            }

            item(key = "links") {
                Column(Modifier.padding(top = 16.dp)) {
                    ListItem(
                        headlineContent = { Text("Settings") },
                        leadingContent = { Icon(Icons.Rounded.Settings, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable(onClick = onSettings),
                    )
                    val context = androidx.compose.ui.platform.LocalContext.current
                    ListItem(
                        headlineContent = { Text("TV mode") },
                        supportingContent = { Text("For big screens, remotes and controllers") },
                        leadingContent = { Icon(Icons.Rounded.Tv, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { io.github.shoalapps.swordfish.tv.TvActivity.open(context) },
                    )
                    ListItem(
                        headlineContent = { Text("About CuttleTube") },
                        leadingContent = { Icon(Icons.Outlined.Info, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable(onClick = onAbout),
                    )
                    if (signedIn) {
                        ListItem(
                            headlineContent = { Text("Sign out") },
                            leadingContent = { Icon(Icons.AutoMirrored.Rounded.Logout, null) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { AppGraph.signOut() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, action: String?, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.weight(1f))
        if (action != null) OutlinedButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun PlaylistEntry(icon: ImageVector, title: String, count: Int, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { if (count > 0) Text("$count videos") },
        leadingContent = { Icon(icon, null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

// ---------------- A signed-in playlist (Watch later, Liked) ----------------

class PlaylistViewModel(private val browseId: String) : ViewModel() {
    var items by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun load() {
        loading = true; error = null
        viewModelScope.launch {
            runCatching { AppGraph.account.playlist(browseId) }
                .onSuccess { items = it }
                .onFailure { error = io.github.shoalapps.swordfish.player.NetworkInfo.friendlyError(it) }
            loading = false
        }
    }
}

@Composable
fun PlaylistScreen(
    browseId: String,
    onBack: () -> Unit,
    onVideo: (VideoItem) -> Unit,
    vm: PlaylistViewModel = viewModel(key = browseId) { PlaylistViewModel(browseId) },
) {
    val online by AppGraph.online.collectAsState()
    LaunchedEffect(online) { vm.load() }
    val title = when (browseId) {
        "VLWL" -> "Watch later"
        "VLLL" -> "Liked videos"
        else -> "Playlist"
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()),
            contentPadding = listPadding(LocalBottomPadding.current),
        ) {
            when {
                vm.loading -> item { SkeletonCards() }
                vm.error != null -> item { ErrorState(vm.error!!, vm::load) }
                vm.items.isEmpty() -> item { EmptyState(Icons.Rounded.History, "Nothing here yet", "Videos you add will show up here.") }
                else -> itemsIndexed(vm.items, key = { _, v -> v.id }) { i, v ->
                    io.github.shoalapps.swordfish.ui.components.VideoRow(v, { onVideo(v) }, Modifier.animateItem().staggeredReveal(i))
                }
            }
        }
    }
}

/** Uses Coil's ordinary thumbnail cache directly, without fetching DeArrow branding. */
@Composable
internal fun ContinueWatchingRow(
    positions: List<io.github.shoalapps.swordfish.data.WatchPosition>,
    onVideo: (VideoItem) -> Unit,
) {
    Column(Modifier.testTag("continue-watching")) {
        SectionHeader("Continue watching", null) {}
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(positions, key = { it.video.id }) { entry ->
                val video = entry.video
                var menu by remember { mutableStateOf(false) }
                Column(Modifier.width(180.dp)) {
                    Column(Modifier.clickable { onVideo(video) }) {
                        AsyncImage(
                            model = video.thumbnail,
                            contentDescription = video.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)),
                        )
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { (entry.positionMs.toFloat() / entry.durationMs).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        )
                        Text(video.title, localise = false, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(video.channelName, localise = false, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(androidx.compose.material.icons.Icons.Rounded.MoreVert, "Watch position options")
                            }
                            androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text("Remove from Continue watching") },
                                    onClick = { AppGraph.store.removeWatchPosition(video.id); menu = false },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
