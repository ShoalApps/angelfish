package io.github.shoalapps.swordfish.data

import io.github.shoalapps.swordfish.AppGraph
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File

/** The last Home feed, kept on this phone so the app opens onto videos while new ones load. */
@Serializable
data class SavedHome(val key: Int, val savedAtMs: Long, val videos: List<VideoItem>, val shorts: List<VideoItem> = emptyList()) {
    /** Only for the same account and feed, and not once it's a day old. */
    fun usable(key: Int, nowMs: Long) = this.key == key && videos.isNotEmpty() && nowMs - savedAtMs in 0..MAX_AGE_MS

    companion object { const val MAX_AGE_MS = 24 * 3600_000L }
}

object HomeCache {
    private const val VIDEOS = 30
    private val file get() = File(AppGraph.app.cacheDir, "home.json")

    @Synchronized fun read(key: Int): SavedHome? = runCatching {
        json.decodeFromString<SavedHome>(file.readText()).takeIf { it.usable(key, System.currentTimeMillis()) }
    }.getOrNull()

    @Synchronized fun write(key: Int, videos: List<VideoItem>, shorts: List<VideoItem>) {
        runCatching { file.writeText(json.encodeToString(SavedHome(key, System.currentTimeMillis(), videos.take(VIDEOS), shorts))) }
    }

    @Synchronized fun clear() { file.delete() }

    /**
     * What Home shows when new videos arrive over saved ones. At the top they take over; further
     * down they follow on, so nothing moves under your finger.
     */
    fun merge(saved: List<VideoItem>, fresh: List<VideoItem>, scrolled: Boolean): List<VideoItem> {
        if (!scrolled) return fresh
        val have = saved.map { it.id }.toSet()
        return saved + fresh.filterNot { it.id in have }
    }
}
