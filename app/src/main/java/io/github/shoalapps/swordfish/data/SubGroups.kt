package io.github.shoalapps.swordfish.data

import kotlinx.serialization.Serializable

/** Subscriptions the user keeps together, such as Music or Study. [channels] are [channelKey]s. */
@Serializable
data class SubGroup(val id: String, val name: String, val channels: Set<String>)

fun SubGroup.has(url: String?): Boolean = channelKey(url)?.let { it in channels } == true

/** Group members among [subs]. Someone unsubscribed from stays in the group, unseen, in case they return. */
fun SubGroup.members(subs: List<Sub>): List<Sub> = subs.filter { has(it.url) }

/**
 * A group's videos: the ones already in the [feed], and [uploads] asked for from its own channels,
 * which reach further back for a channel that posts seldom. Where both have a video, the feed's
 * copy knows more about it, but only the upload is sure to have a time to sort by.
 */
fun SubGroup.videos(feed: List<VideoItem>, uploads: List<VideoItem>): List<VideoItem> {
    val own = feed.filter { has(it.channelUrl) }
    if (uploads.isEmpty()) return own
    val known = own.associateBy { it.id }
    val listed = uploads.distinctBy { it.id }.map { up -> known[up.id]?.let { it.copy(uploadedEpoch = it.uploadedEpoch ?: up.uploadedEpoch) } ?: up }
    val ids = listed.mapTo(HashSet()) { it.id }
    // A live or very new video may be missing from the uploads: it goes first, where the feed had it.
    return own.filterNot { it.id in ids } + listed.sortedByDescending { it.uploadedEpoch ?: 0L }
}

/** Adds [group], or takes the place of the one with its id. */
fun List<SubGroup>.with(group: SubGroup): List<SubGroup> =
    if (any { it.id == group.id }) map { if (it.id == group.id) group else it } else this + group
