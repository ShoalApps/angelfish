package io.github.shoalapps.swordfish.data

import kotlin.random.Random

/** Builds Home from what you've watched on this phone, for people who aren't signed in. */
object Recommender {
    const val SEEDS = 4
    private const val PER_CHANNEL = 3

    /**
     * The watched videos to ask for suggestions from. Half are your latest and half are drawn from
     * further back, so each refresh brings something different. [used] have already been asked.
     */
    fun seeds(history: List<VideoItem>, seed: Int, used: Set<String> = emptySet(), count: Int = SEEDS): List<VideoItem> {
        val left = history.filter { !it.isLive && it.id !in used }.distinctBy { it.id }.take(60)
        val random = Random(seed)
        val latest = left.take(count * 2).shuffled(random).take((count + 1) / 2)
        val older = left.filterNot { it in latest }.shuffled(random).take(count - latest.size)
        return latest + older
    }

    /**
     * Two suggestions, then one upload from a channel you follow, then one more suggestion and
     * something popular. Videos you've watched or were [shown] are left out, and no channel takes over.
     * Each one [turnedDown] makes room for one fewer from its channel, though a channel you follow keeps one.
     */
    fun mix(
        suggested: List<List<VideoItem>>,
        following: List<VideoItem>,
        popular: List<VideoItem>,
        watched: Set<String>,
        shown: Set<String> = emptySet(),
        turnedDown: List<TurnedDown> = emptyList(),
    ): List<VideoItem> {
        val suggestions = interleave(suggested).iterator()
        val uploads = following.iterator()
        val charts = popular.iterator()
        val ordered = mutableListOf<VideoItem>()
        while (suggestions.hasNext() || uploads.hasNext() || charts.hasNext()) {
            repeat(2) { if (suggestions.hasNext()) ordered += suggestions.next() }
            if (uploads.hasNext()) ordered += uploads.next()
            if (suggestions.hasNext()) ordered += suggestions.next()
            if (charts.hasNext()) ordered += charts.next()
        }
        val perChannel = mutableMapOf<String, Int>()
        val declined = turnedDown.perChannel()
        val followed = following.mapTo(HashSet()) { channelOf(it.channelUrl, it.channelName) }
        return ordered.distinctBy { it.id }.filter { v ->
            if (v.id in watched || v.id in shown || v.isShort || turnedDown.has(v)) return@filter false
            val channel = channelOf(v.channelUrl, v.channelName)
            val count = perChannel.getOrDefault(channel, 0)
            perChannel[channel] = count + 1
            channel.isBlank() || count < (PER_CHANNEL - (declined[channel] ?: 0)).coerceAtLeast(if (channel in followed) 1 else 0)
        }
    }

    private fun interleave(lists: List<List<VideoItem>>): List<VideoItem> =
        (0 until (lists.maxOfOrNull { it.size } ?: 0)).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }
}
