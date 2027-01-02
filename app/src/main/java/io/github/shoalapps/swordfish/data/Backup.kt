package io.github.shoalapps.swordfish.data

import java.io.InputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull

/**
 * What the app keeps on this phone, for a file to move to another one. Never the sign-in: a file
 * can end up anywhere, and whoever has the sign-in has the account.
 */
@Serializable
data class Backup(
    val app: String = APP,
    val version: Int = VERSION,
    val settings: Settings? = null,
    val subs: List<Sub> = emptyList(),
    val groups: List<SubGroup> = emptyList(),
    val hidden: List<HiddenChannel> = emptyList(),
    val playlists: List<LocalPlaylist> = emptyList(),
    val history: List<VideoItem> = emptyList(),
    /** When each of those was watched, by id (epoch millis). */
    val historyTimes: Map<String, Long> = emptyMap(),
    val positions: List<WatchPosition> = emptyList(),
    val searches: List<String> = emptyList(),
    val moments: List<Moment> = emptyList(),
    val turnedDown: List<TurnedDown> = emptyList(),
    val followedPlaylists: List<FollowedPlaylist> = emptyList(),
) {
    fun encode(): ByteArray = json.encodeToString(this).toByteArray()

    /** This backup added to what a phone already has. Only the settings are replaced; restoring twice changes nothing. */
    fun addedTo(now: Backup, newId: () -> String): Backup {
        val known = now.subs.mapTo(HashSet()) { channelKey(it.url) }
        val hiddenKeys = now.hidden.mapTo(HashSet()) { channelKey(it.url) }
        return Backup(
            settings = settings ?: now.settings,
            subs = now.subs + subs.filter { known.add(channelKey(it.url)) },
            groups = groups.fold(now.groups) { list, g ->
                val same = list.firstOrNull { it.id == g.id } ?: list.firstOrNull { it.name.equals(g.name, ignoreCase = true) }
                if (same == null) list + g else list.with(same.copy(channels = same.channels + g.channels))
            },
            hidden = now.hidden + hidden.filter { hiddenKeys.add(channelKey(it.url)) },
            playlists = LocalPlaylistCodec().merge(
                now.playlists, LocalPlaylistCodec.Decoded(playlists.map { LocalPlaylistCodec.Playlist(it.name, it.items) }), newId,
            ).playlists,
            history = (now.history + history).distinctBy { it.id }.take(MAX_HISTORY),
            historyTimes = historyTimes + now.historyTimes,
            // Keeps the later of two positions in the same video.
            positions = WatchPositions(now.positions + positions).entries,
            searches = (now.searches + searches).distinctBy { it.lowercase() }.take(MAX_SEARCHES),
            moments = (now.moments + moments).distinctBy { it.id },
            turnedDown = (now.turnedDown + turnedDown).distinctBy { it.id }.take(TurnedDown.MAX),
            followedPlaylists = (now.followedPlaylists + followedPlaylists).distinctBy { it.id },
        )
    }

    companion object {
        const val APP = "CuttleTube"
        const val VERSION = 1
        const val MAX_BYTES = 20 * 1024 * 1024
        const val MAX_HISTORY = 1000
        const val MAX_SEARCHES = 20

        fun read(input: InputStream): Backup {
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                require(out.size() <= MAX_BYTES) { "This file is too large to be a backup." }
            }
            return decode(out.toByteArray().decodeToString())
        }

        /** One damaged entry doesn't lose the others. Anything that isn't a backup is refused. */
        fun decode(text: String): Backup {
            val root = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            require(root != null && (root["app"] as? JsonPrimitive)?.contentOrNull == APP) { "This is not a CuttleTube backup." }
            val version = (root["version"] as? JsonPrimitive)?.intOrNull ?: 0
            require(version in 1..VERSION) { "This backup is from a newer CuttleTube. Update the app, then try again." }
            return Backup(
                settings = root["settings"]?.let { runCatching { json.decodeFromJsonElement<Settings>(it) }.getOrNull() }?.let {
                    it.copy(defaultSpeed = it.defaultSpeed.takeIf { s -> s in 0.25f..4f } ?: 1f, autoDownloadCount = it.autoDownloadCount.coerceIn(0, 50),
                        channelSpeeds = it.channelSpeeds.filterValues { s -> s in 0.25f..4f })
                },
                subs = root.each<Sub>("subs").filter { youtubeChannel(it.url) || VimeoCreators.has(it.url) }.map { it.copy(avatar = if (VimeoCreators.has(it.url)) vimeoPicture(it.avatar) else picture(it.avatar)) },
                groups = root.each<SubGroup>("groups").filter { it.id.isNotBlank() && it.name.isNotBlank() }.distinctBy { it.id },
                hidden = root.each<HiddenChannel>("hidden").filter { youtubeChannel(it.url) || VimeoCreators.has(it.url) },
                playlists = root.each<LocalPlaylist>("playlists").filter { it.name.isNotBlank() }
                    .map { p -> p.copy(items = p.items.mapNotNull(::video).distinctBy { it.id }) },
                history = root.each<VideoItem>("history").mapNotNull(::video),
                historyTimes = root["historyTimes"]?.let { runCatching { json.decodeFromJsonElement<Map<String, Long>>(it) }.getOrNull() }.orEmpty()
                    .filter { (id, at) -> (OfflineVideos.validId(id) || vimeoId.matches(id)) && at > 0 },
                positions = root.each<WatchPosition>("positions").mapNotNull { p -> video(p.video)?.let { p.copy(video = it) } },
                searches = root.each<String>("searches").filter { it.isNotBlank() },
                moments = root.each<Moment>("moments").filter { it.id.isNotBlank() && it.positionMs >= 0 }.distinctBy { it.id }
                    .mapNotNull { m -> video(m.video)?.let { m.copy(video = it, note = m.note.take(Moment.MAX_NOTE)) } },
                turnedDown = root.each<TurnedDown>("turnedDown").filter { OfflineVideos.validId(it.id) }.distinctBy { it.id },
                followedPlaylists = root.each<FollowedPlaylist>("followedPlaylists").filter { it.valid }.distinctBy { it.id },
            )
        }

        private inline fun <reified T> JsonObject.each(name: String): List<T> =
            (this[name] as? JsonArray).orEmpty().mapNotNull { e: JsonElement -> runCatching { json.decodeFromJsonElement<T>(e) }.getOrNull() }

        /** The file could come from anyone, so addresses in it are rebuilt or checked, never just trusted. */
        private fun video(v: VideoItem): VideoItem? = vimeo(v) ?: if (!OfflineVideos.validId(v.id)) null else v.copy(
            url = if (v.isShort) "https://www.youtube.com/shorts/${v.id}" else "https://www.youtube.com/watch?v=${v.id}",
            thumbnail = picture(v.thumbnail) ?: "https://i.ytimg.com/vi/${v.id}/hqdefault.jpg",
            channelUrl = v.channelUrl?.takeIf(::youtubeChannel),
            channelAvatar = picture(v.channelAvatar),
        )

        private fun vimeo(v: VideoItem): VideoItem? {
            val link = SiteLink.of(v.url)?.takeIf { it.site == OtherSite.VIMEO && it.videoId == v.id } ?: return null
            return v.copy(url = link.page, thumbnail = vimeoPicture(v.thumbnail), channelUrl = v.channelUrl?.takeIf(VimeoCreators::has), channelAvatar = vimeoPicture(v.channelAvatar))
        }

        private val vimeoId = Regex("vimeo-[0-9]{5,12}")
        private val vimeoImage = Regex("""https://i\.vimeocdn\.com/\S*""")
        private val channel = Regex("""https?://(www\.|m\.)?youtube\.com/(@|channel/|c/|user/)\S+""", RegexOption.IGNORE_CASE)
        private val image = Regex("""https://([\w-]+\.)*(ytimg\.com|ggpht\.com|googleusercontent\.com)/\S*""", RegexOption.IGNORE_CASE)
        private fun youtubeChannel(url: String) = channel.matches(url)
        private fun vimeoPicture(url: String?) = url?.takeIf(vimeoImage::matches)
        private fun picture(url: String?) = url?.takeIf(image::matches)
    }
}
