package io.github.shoalapps.swordfish.data

import io.github.shoalapps.swordfish.AppGraph

/** Applies the user's feed filters (Shorts off, live, watched, keywords, hidden channels) to any list of videos. */
object FeedFilter {
    /**
     * [hideChannels] is off for things the user opened on purpose: a channel page or a playlist.
     * [turnedDown] leaves out what they said they're not interested in; off when they searched for it.
     */
    fun apply(list: List<VideoItem>, hideChannels: Boolean = true, turnedDown: Boolean = hideChannels): List<VideoItem> {
        val s = AppGraph.store.settings.value
        val keywords = s.keywordFilter.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val watched = if (s.hideWatched) AppGraph.store.history.value.map { it.id }.toSet() else emptySet()
        val hidden = if (hideChannels) AppGraph.store.hiddenChannels.value else emptyList()
        val declined = if (turnedDown) AppGraph.store.turnedDown.value.mapTo(HashSet()) { it.id } else emptySet<String>()
        return list.distinctBy { it.id }.filter { v ->
            !(s.shortsDisabled && (v.isShort || v.url.contains("/shorts/"))) &&
                !(s.hideLive && v.isLive) &&
                v.id !in watched &&
                v.id !in declined &&
                !hidden.hides(v) &&
                keywords.none { k -> v.title.lowercase().contains(k) || v.channelName.lowercase().contains(k) }
        }
    }

    fun entries(list: List<Entry>): List<Entry> {
        val allowed = apply(list.filterIsInstance<Entry.Video>().map { it.item }, turnedDown = false).map { it.id }.toSet()
        val hidden = AppGraph.store.hiddenChannels.value
        return list.filter { if (it is Entry.Video) it.item.id in allowed else !hidden.hides(it) }.distinctBy { it.key() }
    }

    /** Unique key for lists; duplicates would crash a LazyColumn. */
    fun Entry.key() = when (this) {
        is Entry.Video -> "v" + item.id
        is Entry.Channel -> "c" + item.url
    }

    /** Clean share link: no tracking parameters, optional timestamp. */
    fun shareUrl(id: String, url: String, atSeconds: Long = 0): String {
        if (!AppGraph.store.settings.value.sanitizeShareLinks) return url
        return if (atSeconds > 0) "https://youtu.be/$id?t=$atSeconds" else "https://youtu.be/$id"
    }
}
