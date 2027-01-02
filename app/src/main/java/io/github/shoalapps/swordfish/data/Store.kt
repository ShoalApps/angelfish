package io.github.shoalapps.swordfish.data

import android.content.Context
import io.github.shoalapps.swordfish.player.PlaybackQueue
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

@Serializable
data class Settings(
    // Appearance
    /** 0 = follow system, 1 = light, 2 = dark */
    val theme: Int = 0,
    val dynamicColor: Boolean = true,
    /** Pure black backgrounds whenever the dark theme shows */
    val pitchBlack: Boolean = false,

    // Feed
    /** "recommended" or "learning" */
    val feedMode: String = "recommended",
    val learningTopics: Set<String> = setOf("science", "technology", "engineering", "maths"),

    // Shorts
    val shortsDisabled: Boolean = false,
    /** "youtube", "tiktok" or "reels" */
    val shortsLayout: String = "youtube",
    /** Max Shorts per visit to the Shorts tab; 0 = no limit */
    val shortsSessionLimit: Int = 0,
    /** Max minutes of Shorts per day; 0 = no limit */
    val shortsDailyMinutes: Int = 0,

    // Quality
    val qualityWifi: Int = 1080,
    val qualityMobile: Int = 720,

    // Offline videos. Automatic copies are disposable; explicit downloads are kept.
    val offlineMode: Boolean = false,
    val cacheCurrentVideo: Boolean = false,
    val autoDownloadCount: Int = 0,
    val downloadWifiOnly: Boolean = true,

    // New subscriptions inherit this bell setting. Existing bells stay unchanged.
    val defaultNotifications: NotificationMode = NotificationMode.ALL,
    val notificationDailyLimit: Int = 10,
    /** Holds upload notifications back between these hours of the day; see [QuietHours]. */
    val quietHours: Boolean = false,
    val quietFrom: Int = 22,
    val quietUntil: Int = 7,

    // Playback
    val backgroundPlay: Boolean = true,
    val rememberWatchPositions: Boolean = true,
    /** Stops videos being added to the history kept on this phone. */
    val pauseHistory: Boolean = false,
    val autoPip: Boolean = true,
    val autoplayNext: Boolean = true,

    // SponsorBlock / community
    val sponsorBlock: Boolean = true,
    val sbSkip: Set<String> = setOf("sponsor", "selfpromo", "interaction"),
    /** Kinds of segment that get a button to skip them, rather than being skipped for you. */
    val sbAsk: Set<String> = emptySet(),
    val deArrow: Boolean = true,
    val ryd: Boolean = true,

    // ---- Developer settings (Morphe-style tweaks) ----
    val developerMode: Boolean = false,
    /** Vimeo's Staff Picks among YouTube's videos on Home. */
    val vimeoOnHome: Boolean = false,
    // Feed filters
    val hideLive: Boolean = false,
    val hideWatched: Boolean = false,
    val hideShortsShelf: Boolean = false,
    val keywordFilter: String = "",
    // Player
    val rememberSpeed: Boolean = false,
    val defaultSpeed: Float = 1f,
    /** Channels with a speed of their own, by [channelKey]. */
    val channelSpeeds: Map<String, Float> = emptyMap(),
    val doubleTapSeconds: Int = 10,
    /** Brightness and volume by swiping in full screen. Off, a swipe down leaves full screen. */
    val swipeGestures: Boolean = false,
    /** Suggests a break after this many minutes in a row; 0 never does. */
    val breakMinutes: Int = 0,
    /** Plays past the pauses in speech. */
    val skipSilence: Boolean = false,
    /** A place in [io.github.shoalapps.swordfish.player.Sound.BOOSTS]. */
    val volumeBoost: Int = 0,
    /** Captions stay on from one video to the next, in this language when a video has it. */
    val captionsOn: Boolean = false,
    val captionLanguage: String = "",
    /** A place in [io.github.shoalapps.swordfish.player.Captions.SIZES]. */
    val captionSize: Int = 1,
    val loopVideo: Boolean = false,
    /** In full screen, crop the video a little instead of showing black bars. Pinching changes it. */
    val fillScreen: Boolean = false,
    // Layout
    val compactFeed: Boolean = false,
    val hideRelated: Boolean = false,
    val hideComments: Boolean = false,
    val navLabels: Boolean = true,
    val hideSubsAvatars: Boolean = false,
    // Misc
    val sanitizeShareLinks: Boolean = true,
    // Look
    val ambientMode: Boolean = true,

    // Updates
    /** Check GitHub once a day for a newer release. */
    val autoUpdate: Boolean = true,
) {
    fun skipMode(category: String): SkipMode = when (category) {
        in sbSkip -> SkipMode.SKIP
        in sbAsk -> SkipMode.ASK
        else -> SkipMode.OFF
    }

    fun withSkipMode(category: String, mode: SkipMode): Settings = copy(
        sbSkip = if (mode == SkipMode.SKIP) sbSkip + category else sbSkip - category,
        sbAsk = if (mode == SkipMode.ASK) sbAsk + category else sbAsk - category,
    )

    /** How fast a channel's videos start: at its own speed if it has one. */
    fun speedFor(channelUrl: String?): Float = channelKey(channelUrl)?.let { channelSpeeds[it] } ?: defaultSpeed
}

/** Topics for the Learning feed: key, label, search phrases. */
object LearningTopics {
    data class Topic(val key: String, val label: String, val queries: List<String>)

    val all = listOf(
        Topic("science", "Science", listOf("science explained", "science documentary")),
        Topic("technology", "Technology", listOf("how technology works", "tech explained")),
        Topic("engineering", "Engineering", listOf("engineering explained", "how it's made engineering")),
        Topic("maths", "Maths", listOf("maths explained", "mathematics lecture")),
        Topic("computing", "Computing", listOf("computer science explained", "programming tutorial")),
        Topic("electronics", "Electronics", listOf("electronics explained", "circuit design tutorial")),
        Topic("physics", "Physics", listOf("physics explained", "physics lecture")),
        Topic("chemistry", "Chemistry", listOf("chemistry explained", "chemistry experiments")),
        Topic("biology", "Biology", listOf("biology explained", "nature documentary")),
        Topic("space", "Space", listOf("space and astronomy explained", "astrophysics")),
        Topic("history", "History", listOf("history documentary", "history explained")),
        Topic("geography", "Geography", listOf("geography explained", "how countries work")),
        Topic("languages", "Languages", listOf("learn a language lesson", "linguistics explained")),
        Topic("economics", "Economics", listOf("economics explained", "how money works")),
    )

    fun of(key: String) = all.firstOrNull { it.key == key }
}

@Serializable
data class Sub(val url: String, val name: String, val avatar: String? = null,
    val notifications: NotificationMode = NotificationMode.NONE)

@Serializable
enum class NotificationMode(val label: String) {
    ALL("All"), PERSONALISED("Personalised"), NONE("None")
}

@Serializable
data class Account(val name: String, val handle: String? = null, val avatar: String? = null)

/** Settings, subscriptions, history and sign-in, saved privately on the phone. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("tube", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load<Settings>("settings") ?: Settings())
    val settings: StateFlow<Settings> = _settings

    init {
        // Automatic downloads used to start out on, and slowed playback. Everyone starts over with them off once.
        if (!prefs.getBoolean("automatic-downloads-reset", false)) {
            _settings.value = _settings.value.copy(cacheCurrentVideo = false, autoDownloadCount = 0)
            prefs.edit().putString("settings", json.encodeToString(_settings.value)).putBoolean("automatic-downloads-reset", true).apply()
        }
        // Brightness and volume swipes used to start out on, and got in the way of leaving full screen.
        if (!prefs.getBoolean("swipe-controls-reset", false)) {
            _settings.value = _settings.value.copy(swipeGestures = false)
            prefs.edit().putString("settings", json.encodeToString(_settings.value)).putBoolean("swipe-controls-reset", true).apply()
        }
    }

    private val _subs = MutableStateFlow(load<List<Sub>>("subs") ?: emptyList())
    val subs: StateFlow<List<Sub>> = _subs

    private val _subGroups = MutableStateFlow(load<List<SubGroup>>("subGroups") ?: emptyList())
    val subGroups: StateFlow<List<SubGroup>> = _subGroups

    private val _moments = MutableStateFlow(load<List<Moment>>("moments") ?: emptyList())
    val moments: StateFlow<List<Moment>> = _moments

    fun saveMoment(video: VideoItem, positionMs: Long, note: String) {
        _moments.update { it + Moment(java.util.UUID.randomUUID().toString(), video, positionMs.coerceAtLeast(0), note, System.currentTimeMillis()) }
        save("moments", _moments.value)
    }

    fun removeMoment(id: String) {
        _moments.update { list -> list.filterNot { it.id == id } }
        save("moments", _moments.value)
    }

    private val _hiddenChannels = MutableStateFlow(load<List<HiddenChannel>>("hiddenChannels") ?: emptyList())
    val hiddenChannels: StateFlow<List<HiddenChannel>> = _hiddenChannels

    private val _turnedDown = MutableStateFlow(load<List<TurnedDown>>("turnedDown") ?: emptyList())
    val turnedDown: StateFlow<List<TurnedDown>> = _turnedDown

    private val _history = MutableStateFlow(load<List<VideoItem>>("history") ?: emptyList())
    val history: StateFlow<List<VideoItem>> = _history

    /** When each video in the history was last watched, by id (epoch millis). Older entries have none. */
    private val _historyTimes = MutableStateFlow(load<Map<String, Long>>("historyTimes") ?: emptyMap())
    val historyTimes: StateFlow<Map<String, Long>> = _historyTimes

    // Separate preferences are excluded from Android backup and device transfer.
    private val watchPrefs = context.getSharedPreferences("watch-positions", Context.MODE_PRIVATE)
    private val _watchPositions = MutableStateFlow(WatchPositions.decode(watchPrefs.getString("positions", null)).entries)
    val watchPositions: StateFlow<List<WatchPosition>> = _watchPositions

    private val _watchTime = MutableStateFlow<WatchTime>(
        watchPrefs.getString("time", null)?.let { runCatching { json.decodeFromString<Map<String, Long>>(it) }.getOrNull() } ?: emptyMap(),
    )
    val watchTime: StateFlow<WatchTime> = _watchTime

    fun addWatchTime(ms: Long) = changeWatchTime { it.adding(ms, java.time.LocalDate.now()) }
    fun clearWatchTime() = changeWatchTime { emptyMap() }

    private fun changeWatchTime(change: (WatchTime) -> WatchTime) {
        _watchTime.update(change)
        watchPrefs.edit().putString("time", json.encodeToString(_watchTime.value)).apply()
    }

    // One writer preserves ordering (in particular clear/remove after a periodic save).
    // Encoding and synchronous durability both happen on IO, never the player/UI thread.
    private val watchWrites = kotlinx.coroutines.channels.Channel<Pair<List<WatchPosition>?, kotlinx.coroutines.CompletableDeferred<Unit>?>>(
        kotlinx.coroutines.channels.Channel.UNLIMITED,
    )
    private val watchScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    private val watchWriter = watchScope.launch {
        for ((snapshot, done) in watchWrites) {
            if (snapshot != null) watchPrefs.edit().putString("positions", WatchPositions(snapshot).encode()).commit()
            done?.complete(Unit)
        }
    }

    fun recordWatchPosition(video: VideoItem, positionMs: Long, durationMs: Long, nowMs: Long = System.currentTimeMillis()) {
        if (!settings.value.rememberWatchPositions) return
        changeWatchPositions { it.record(video, positionMs, durationMs, nowMs) }
    }

    fun removeWatchPosition(id: String) = changeWatchPositions { it.remove(id) }
    fun clearWatchPositions() = changeWatchPositions { WatchPositions() }

    private fun changeWatchPositions(change: (WatchPositions) -> WatchPositions) {
        val after = change(WatchPositions(_watchPositions.value)).entries
        if (after == _watchPositions.value) return
        _watchPositions.value = after
        watchWrites.trySend(after to null)
    }

    /** Barrier for local persistence tests; callers must never block the main thread. */
    suspend fun awaitWatchPositionWrites() {
        val done = kotlinx.coroutines.CompletableDeferred<Unit>()
        watchWrites.send(null to done)
        done.await()
    }

    private val _queue = MutableStateFlow(PlaybackQueue(load<List<VideoItem>>("queue").orEmpty()).items)
    val queue: StateFlow<List<VideoItem>> = _queue
    private var queueCurrentId: String? = null

    fun queueCurrent(id: String?) {
        queueCurrentId = id
        if (id != null) changeQueue { it.remove(id) }
    }

    fun addToQueue(item: VideoItem) = changeQueue { it.add(item, queueCurrentId) }
    fun playNext(item: VideoItem) = changeQueue { it.playNext(item, queueCurrentId) }
    fun removeFromQueue(id: String) = changeQueue { it.remove(id) }
    fun moveInQueue(id: String, offset: Int) = changeQueue { it.move(id, offset) }
    fun reorderQueue(ids: List<String>) = changeQueue { it.reordered(ids) }
    fun restoreToQueue(before: List<VideoItem>) = changeQueue { it.restored(before, queueCurrentId) }
    fun clearQueue() = changeQueue { it.clear() }

    fun advanceQueue(): VideoItem? {
        val (next, remaining) = PlaybackQueue(_queue.value).advance(queueCurrentId)
        changeQueue { remaining }
        return next
    }

    private fun changeQueue(change: (PlaybackQueue) -> PlaybackQueue): Boolean {
        val items = change(PlaybackQueue(_queue.value)).items
        if (items == _queue.value) return false
        _queue.value = items
        save("queue", items)
        return true
    }

    // Each playlist has its own record so one damaged record cannot hide the others.
    private val playlistPrefix = "local-playlist:"
    private val _playlists = MutableStateFlow(LocalPlaylists(prefs.all.mapNotNull { (key, value) ->
        if (key.startsWith(playlistPrefix) && value is String)
            LocalPlaylists.read(key.removePrefix(playlistPrefix), value) else null
    }).playlists.sortedBy { it.name.lowercase() })
    val playlists: StateFlow<List<LocalPlaylist>> = _playlists

    fun createPlaylist(name: String): String? {
        if (name.isBlank()) return null
        val id = java.util.UUID.randomUUID().toString()
        changePlaylists { it.create(id, name) }
        return id
    }

    /** Without an account, Watch later is a playlist on this phone, made the first time it's used. */
    fun watchLater(name: String): LocalPlaylist? =
        playlists.value.firstOrNull { it.id == WATCH_LATER } ?: playlists.value.firstOrNull { it.name.equals(name, ignoreCase = true) }

    /** False when it's already there. [name] is what a new list is called. */
    fun saveToWatchLater(item: VideoItem, name: String): Boolean {
        val id = watchLater(name)?.id ?: WATCH_LATER
        return changePlaylists { it.create(id, name).add(id, item) }
    }

    /** Keeps a copy of a YouTube playlist with your own. */
    fun savePlaylist(name: String, items: List<VideoItem>) {
        val id = java.util.UUID.randomUUID().toString()
        changePlaylists { LocalPlaylists(it.playlists + LocalPlaylist(id, name.ifBlank { "Playlist" }, items)) }
    }

    fun renamePlaylist(id: String, name: String) = changePlaylists { it.rename(id, name) }
    fun deletePlaylist(id: String) = changePlaylists { it.delete(id) }
    fun addToPlaylist(id: String, item: VideoItem) = changePlaylists { it.add(id, item) }
    fun addAllToPlaylist(id: String, items: List<VideoItem>) = changePlaylists { items.fold(it) { lists, item -> lists.add(id, item) } }
    fun removeFromPlaylist(id: String, videoId: String): Boolean = removeFromPlaylist(id, setOf(videoId))
    fun removeFromPlaylist(id: String, videoIds: Set<String>): Boolean = changePlaylists { videoIds.fold(it) { lists, v -> lists.remove(id, v) } }
    fun reorderPlaylist(id: String, ids: List<String>) = changePlaylists { it.reorder(id, ids) }
    /** Undoes [removeFromPlaylist]. The videos come with the places they had, first to last. */
    fun putBackInPlaylist(id: String, videos: List<IndexedValue<VideoItem>>) =
        changePlaylists { videos.fold(it) { lists, (index, video) -> lists.putBack(id, video, index) } }
    fun moveInPlaylist(id: String, videoId: String, offset: Int) = changePlaylists { it.move(id, videoId, offset) }

    private val _followedPlaylists = MutableStateFlow(load<List<FollowedPlaylist>>("followedPlaylists") ?: emptyList())
    val followedPlaylists: StateFlow<List<FollowedPlaylist>> = _followedPlaylists

    /** The newest comes first. */
    fun setPlaylistFollowed(playlist: FollowedPlaylist, followed: Boolean) {
        _followedPlaylists.update { list -> list.filterNot { it.id == playlist.id }.let { if (followed) listOf(playlist) + it else it } }
        save("followedPlaylists", _followedPlaylists.value)
    }

    fun importPlaylists(incoming: LocalPlaylistCodec.Decoded): LocalPlaylistCodec.Imported {
        val imported = LocalPlaylistCodec().merge(_playlists.value, incoming) { java.util.UUID.randomUUID().toString() }
        changePlaylists { LocalPlaylists(imported.playlists) }
        return imported
    }

    private fun changePlaylists(change: (LocalPlaylists) -> LocalPlaylists): Boolean {
        val before = _playlists.value
        val after = change(LocalPlaylists(before)).playlists
        if (before == after) return false
        val editor = prefs.edit()
        before.filter { old -> after.none { it.id == old.id } }.forEach { editor.remove(playlistPrefix + it.id) }
        after.filter { it !in before }.forEach { editor.putString(playlistPrefix + it.id, json.encodeToString(it)) }
        editor.apply()
        _playlists.value = after
        return true
    }

    fun addAllToQueue(items: List<VideoItem>) = changeQueue { queue ->
        items.fold(queue) { result, item -> result.add(item, queueCurrentId) }
    }

    /** Keep the first choice even if it's currently playing; the existing queue jump opens it. */
    fun replaceQueue(items: List<VideoItem>) = changeQueue { PlaybackQueue(items) }

    private val _searches = MutableStateFlow(load<List<String>>("searches") ?: emptyList())
    val searches: StateFlow<List<String>> = _searches

    fun addSearch(q: String) {
        val t = q.trim()
        if (t.isEmpty()) return
        _searches.update { (listOf(t) + it.filterNot { s -> s.equals(t, true) }).take(Backup.MAX_SEARCHES) }
        save("searches", _searches.value)
    }

    fun removeSearch(q: String) {
        _searches.update { it - q }
        save("searches", _searches.value)
    }

    private val _cookie = MutableStateFlow(prefs.getString("cookie", null))
    val cookie: StateFlow<String?> = _cookie

    private val _pageId = MutableStateFlow(prefs.getString("pageId", null))
    /** Which Brand Account channel to act as; null means the main channel. */
    val pageId: StateFlow<String?> = _pageId

    private val _account = MutableStateFlow(load<Account>("account"))
    val account: StateFlow<Account?> = _account

    val signedIn: Boolean get() = _cookie.value?.contains("SAPISID") == true

    fun updateSettings(change: (Settings) -> Settings) {
        _settings.update(change)
        save("settings", _settings.value)
    }

    fun isSubscribed(url: String?) = url != null && _subs.value.any { it.url == url }

    /** Returns true if now subscribed. */
    fun toggleSub(sub: Sub): Boolean {
        val nowSubscribed = !isSubscribed(sub.url)
        _subs.update { list -> if (nowSubscribed) list + sub.copy(notifications = settings.value.defaultNotifications) else list.filterNot { it.url == sub.url } }
        save("subs", _subs.value)
        return nowSubscribed
    }

    fun setNotifications(url: String, mode: NotificationMode) {
        _subs.update { list -> list.map { if (it.url == url) it.copy(notifications = mode) else it } }
        save("subs", _subs.value)
    }

    fun mergeSubs(incoming: List<Sub>) {
        _subs.update { list ->
            val known = list.map { it.url }.toSet()
            list + incoming.filterNot { it.url in known }
        }
        save("subs", _subs.value)
    }

    fun replaceSubs(list: List<Sub>) {
        // YouTube's list doesn't carry bells, so keep the ones set on this phone.
        _subs.update { old ->
            val bells = old.associate { it.url to it.notifications }
            // Nor the people followed on Vimeo, whom it knows nothing of.
            list.map { it.copy(notifications = bells[it.url] ?: it.notifications) } + old.filter { VimeoCreators.has(it.url) }
        }
        save("subs", _subs.value)
    }

    /** Adds a group, or changes the one with this id. */
    fun saveSubGroup(group: SubGroup) {
        _subGroups.update { it.with(group) }
        save("subGroups", _subGroups.value)
    }

    fun deleteSubGroup(id: String) {
        _subGroups.update { list -> list.filterNot { it.id == id } }
        save("subGroups", _subGroups.value)
    }

    /** Newest first; hiding a channel again just moves it to the top. */
    fun hideChannel(url: String, name: String) {
        val key = channelKey(url) ?: return
        _hiddenChannels.update { list -> listOf(HiddenChannel(url, name)) + list.filterNot { channelKey(it.url) == key } }
        save("hiddenChannels", _hiddenChannels.value)
    }

    fun unhideChannel(url: String) {
        val key = channelKey(url)
        _hiddenChannels.update { list -> list.filterNot { channelKey(it.url) == key } }
        save("hiddenChannels", _hiddenChannels.value)
    }

    /** Newest first. Kept on this phone; YouTube isn't told. */
    fun notInterested(video: VideoItem) {
        _turnedDown.update { list ->
            (listOf(TurnedDown(video.id, video.channelUrl, video.channelName)) + list.filterNot { it.id == video.id }).take(TurnedDown.MAX)
        }
        save("turnedDown", _turnedDown.value)
    }

    fun interestedAgain(id: String) {
        _turnedDown.update { list -> list.filterNot { it.id == id } }
        save("turnedDown", _turnedDown.value)
    }

    fun clearTurnedDown() {
        _turnedDown.value = emptyList()
        save("turnedDown", _turnedDown.value)
    }

    fun setPageId(id: String?) {
        _pageId.value = id
        prefs.edit().putString("pageId", id).apply()
    }

    /** Minutes of Shorts watched today. Resets at midnight. */
    fun shortsMsToday(): Long {
        val today = java.time.LocalDate.now().toString()
        return if (prefs.getString("shortsDay", null) == today) prefs.getLong("shortsMs", 0) else 0
    }

    fun addShortsMs(ms: Long) {
        val today = java.time.LocalDate.now().toString()
        val base = shortsMsToday()
        prefs.edit().putString("shortsDay", today).putLong("shortsMs", base + ms).apply()
        addWatchTime(ms)
    }

    /** When the app last asked GitHub for a newer release (epoch millis). */
    var lastUpdateCheck: Long
        get() = prefs.getLong("lastUpdateCheck", 0)
        set(value) = prefs.edit().putLong("lastUpdateCheck", value).apply()

    fun addHistory(item: VideoItem) {
        if (settings.value.pauseHistory) return
        _historyTimes.update { it + (item.id to System.currentTimeMillis()) }
        changeHistory { list -> (listOf(item) + list.filterNot { it.id == item.id }).take(Backup.MAX_HISTORY) }
    }

    /** Fills in what wasn't known yet when [item] was added. It keeps its place. */
    fun updateHistory(item: VideoItem) {
        if (history.value.any { it.id == item.id && it != item }) changeHistory { list -> list.map { if (it.id == item.id) item else it } }
    }

    fun removeFromHistory(ids: Set<String>) = changeHistory { list -> list.filterNot { it.id in ids } }

    /** Undoes [removeFromHistory]. The videos come with the places they had, first to last, and [times] says when they were watched. */
    fun putBackInHistory(videos: List<IndexedValue<VideoItem>>, times: Map<String, Long>) {
        val missing = videos.filter { (_, v) -> history.value.none { it.id == v.id } }
        _historyTimes.update { now -> now + times.filterKeys { id -> missing.any { it.value.id == id } } }
        changeHistory { list -> list.toMutableList().apply { missing.forEach { (index, v) -> add(index.coerceIn(0, size), v) } } }
    }

    /**
     * Adds videos from a file in between the ones already here, by when they were watched. What the phone noted
     * itself is kept as it is and never pushed out. Returns how many were new.
     */
    fun importHistory(found: WatchHistoryFile.Found): Int {
        val now = history.value
        val known = now.mapTo(HashSet()) { it.id }
        val fresh = found.videos.filter { it.id !in known }.take((Backup.MAX_HISTORY - now.size).coerceAtLeast(0))
        _historyTimes.update { found.times.filterKeys { id -> id !in known } + it }
        val times = historyTimes.value
        val (dated, undated) = (now + fresh).partition { it.id in times }
        changeHistory { dated.sortedByDescending { times[it.id] } + undated }
        return fresh.size
    }

    fun clearHistory(range: HistoryRange = HistoryRange.ALL) {
        val now = System.currentTimeMillis()
        changeHistory { list -> list.filterNot { range.covers(historyTimes.value[it.id], now) } }
    }

    private fun changeHistory(change: (List<VideoItem>) -> List<VideoItem>) {
        _history.update(change)
        val kept = _history.value.mapTo(HashSet()) { it.id }
        _historyTimes.update { times -> times.filterKeys { it in kept } }
        save("history", _history.value)
        save("historyTimes", _historyTimes.value)
    }

    fun setCookie(cookie: String?) {
        _cookie.value = cookie
        prefs.edit().putString("cookie", cookie).apply()
    }

    fun setAccount(account: Account?) {
        _account.value = account
        if (account == null) prefs.edit().remove("account").apply() else save("account", account)
    }

    /** Everything a backup keeps. Not the sign-in, nor the queue, which is only for now. */
    fun snapshot() = Backup(
        settings = settings.value, subs = subs.value, groups = subGroups.value, hidden = hiddenChannels.value,
        playlists = playlists.value, history = history.value, historyTimes = historyTimes.value, positions = watchPositions.value, searches = searches.value,
        moments = moments.value, turnedDown = turnedDown.value, followedPlaylists = followedPlaylists.value,
    )

    fun restore(backup: Backup) {
        val all = backup.addedTo(snapshot()) { java.util.UUID.randomUUID().toString() }
        all.settings?.let { restored -> updateSettings { restored } }
        // Signed in, the list is YouTube's, and following someone there is not for a file to do.
        if (!signedIn) { _subs.value = all.subs; save("subs", all.subs) } else mergeSubs(all.subs.filter { VimeoCreators.has(it.url) })
        _subGroups.value = all.groups; save("subGroups", all.groups)
        _hiddenChannels.value = all.hidden; save("hiddenChannels", all.hidden)
        changePlaylists { LocalPlaylists(all.playlists) }
        _historyTimes.value = all.historyTimes
        changeHistory { all.history }
        changeWatchPositions { WatchPositions(all.positions) }
        _searches.value = all.searches; save("searches", all.searches)
        _moments.value = all.moments; save("moments", all.moments)
        _followedPlaylists.value = all.followedPlaylists; save("followedPlaylists", all.followedPlaylists)
        _turnedDown.value = all.turnedDown; save("turnedDown", all.turnedDown)
    }

    private inline fun <reified T> load(key: String): T? =
        prefs.getString(key, null)?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }

    private inline fun <reified T> save(key: String, value: T) {
        prefs.edit().putString(key, json.encodeToString(value)).apply()
    }

    companion object {
        const val WATCH_LATER = "watch-later"
    }
}
