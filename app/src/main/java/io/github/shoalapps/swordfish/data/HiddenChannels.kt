package io.github.shoalapps.swordfish.data

import kotlinx.serialization.Serializable

/** A channel the user chose never to see in feeds, search or suggestions. */
@Serializable
data class HiddenChannel(val url: String, val name: String)

private val youtubeHost = Regex("""^(?:https?://)?(?:(?:www|m)\.)?youtube\.com""", RegexOption.IGNORE_CASE)

/**
 * One form for the many ways a channel is linked: the UC id where there is one, otherwise the
 * handle or custom name, which ignore capitals. Null when there's nothing to go on.
 */
fun channelKey(url: String?): String? {
    val text = url?.trim().orEmpty()
    channelIdOf(text)?.let { return it }
    val path = text.substringBefore('?').substringBefore('#').replace(youtubeHost, "").trim('/')
    if (path.isEmpty()) return null
    val parts = path.split('/')
    // Drop tab names such as /videos.
    val channel = when {
        parts[0].startsWith("@") -> parts[0]
        parts.size > 1 && parts[0] in setOf("channel", "c", "user") -> parts[0] + "/" + parts[1]
        else -> path
    }
    return channel.lowercase()
}

/**
 * Matches by channel link. Names aren't unique, so they only count for a video that arrived
 * without a link, and a blank name never matches.
 */
fun List<HiddenChannel>.hides(url: String?, name: String): Boolean {
    if (isEmpty()) return false
    val key = channelKey(url)
    if (key != null) return any { channelKey(it.url) == key }
    val wanted = name.trim()
    return wanted.isNotEmpty() && any { it.name.trim().equals(wanted, ignoreCase = true) }
}

fun List<HiddenChannel>.hides(video: VideoItem): Boolean = hides(video.channelUrl, video.channelName)

fun List<HiddenChannel>.hides(entry: Entry): Boolean = when (entry) {
    is Entry.Video -> hides(entry.item)
    is Entry.Channel -> hides(entry.item.url, entry.item.name)
}
