package io.github.shoalapps.swordfish.data

import kotlinx.serialization.Serializable

/** A suggestion the user turned down. Its channel is kept too, so that channel comes up less. */
@Serializable
data class TurnedDown(val id: String, val channelUrl: String? = null, val channelName: String = "") {
    companion object { const val MAX = 500 }
}

fun List<TurnedDown>.has(video: VideoItem): Boolean = any { it.id == video.id }

/** One name for a video's channel, however it's linked. Blank when nothing says whose it is. */
fun channelOf(url: String?, name: String): String = channelKey(url) ?: name

/** How many suggestions were turned down from each channel. */
fun List<TurnedDown>.perChannel(): Map<String, Int> =
    groupingBy { channelOf(it.channelUrl, it.channelName) }.eachCount() - ""
