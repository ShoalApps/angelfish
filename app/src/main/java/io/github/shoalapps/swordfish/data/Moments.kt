package io.github.shoalapps.swordfish.data

import kotlinx.serialization.Serializable

/** A point in a video worth coming back to, with an optional [note]. */
@Serializable
data class Moment(val id: String, val video: VideoItem, val positionMs: Long, val note: String = "", val savedAtMs: Long = 0) {
    companion object { const val MAX_NOTE = 2_000 }
}

/** The moments of one video, in the order they happen. */
fun List<Moment>.of(videoId: String?): List<Moment> = filter { it.video.id == videoId }.sortedBy { it.positionMs }

/** Every video with moments, the last one added to first. */
fun List<Moment>.byVideo(): List<List<Moment>> =
    sortedByDescending { it.savedAtMs }.map { it.video.id }.distinct().map { of(it) }

/** Looks in notes, titles and channel names. */
fun List<Moment>.search(query: String): List<Moment> {
    val q = query.trim()
    return if (q.isEmpty()) this else filter { m -> listOf(m.note, m.video.title, m.video.channelName).any { it.contains(q, ignoreCase = true) } }
}

/** One video's moments as text to send or keep with other notes, each with a link that starts there. */
fun List<Moment>.asText(): String {
    val video = firstOrNull()?.video ?: return ""
    return (listOf(video.title) + map { m ->
        val at = m.positionMs / 1000
        listOf(formatDuration(at), m.note.trim(), "https://youtu.be/${video.id}?t=$at").filter { it.isNotEmpty() }.joinToString("  ")
    }).joinToString("\n")
}
