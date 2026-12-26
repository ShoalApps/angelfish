package io.github.shoalapps.swordfish.data

import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem

/** The parts of a channel CuttleTube shows, in the order it shows them. */
enum class ChannelTab(val label: String, internal val filter: String) {
    VIDEOS("Videos", ChannelTabs.VIDEOS),
    SHORTS("Shorts", ChannelTabs.SHORTS),
    LIVE("Live", ChannelTabs.LIVESTREAMS),
    PLAYLISTS("Playlists", ChannelTabs.PLAYLISTS);

    companion object {
        /** The tabs a channel has. YouTube leaves out the empty ones. */
        fun of(handlers: List<ListLinkHandler>): Map<ChannelTab, ListLinkHandler> =
            entries.mapNotNull { tab -> handlers.firstOrNull { tab.filter in it.contentFilters }?.let { tab to it } }.toMap()
    }
}

data class ChannelDetails(
    val url: String,
    val name: String,
    val avatar: String?,
    val banner: String?,
    val subscribers: Long,
    val description: String?,
    val tabs: Map<ChannelTab, ListLinkHandler>,
)

/** A playlist on YouTube. [count] is -1 when YouTube doesn't say. */
data class PlaylistItem(val id: String, val title: String, val thumbnail: String?, val count: Long)

/** Part of a channel's tab: [playlists] for that tab, [videos] for the others. */
data class ChannelPage(val videos: List<VideoItem> = emptyList(), val playlists: List<PlaylistItem> = emptyList(), val next: Page? = null)

data class PlaylistPage(val title: String, val by: String, val count: Long, val videos: List<VideoItem>, val next: Page?)

/** Where channel and playlist pages come from. The tests use a made-up one. */
interface ChannelSource {
    suspend fun channel(url: String): ChannelDetails
    suspend fun channelTab(channel: ChannelDetails, tab: ChannelTab, page: Page? = null): ChannelPage
    suspend fun channelSearch(channel: ChannelDetails, query: String, page: Page? = null): ChannelPage
    /** Later pages have only [PlaylistPage.videos] and [PlaylistPage.next]. */
    suspend fun publicPlaylist(id: String, page: Page? = null): PlaylistPage
}

private val listParam = Regex("""[?&]list=([A-Za-z0-9_-]{10,})""")

/** The id in a playlist's address. Watch later and Liked are private, and have short ids that don't count. */
fun playlistIdOf(url: String): String? = listParam.find(url)?.groupValues?.get(1)

fun PlaylistInfoItem.toPlaylist(): PlaylistItem? =
    playlistIdOf(url.orEmpty())?.let { PlaylistItem(it, name.orEmpty(), thumbnails.bestUrl(), streamCount) }
