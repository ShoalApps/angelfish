package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommenderTest {
    private fun video(id: String, channel: String = "channel $id", live: Boolean = false) =
        VideoItem(url = "https://youtu.be/$id", id = id, title = id, channelName = channel, isLive = live)

    private val history = (1..30).map { video("h$it") }

    @Test fun seedsIncludeRecentVideosAndNeverRepeat() {
        val first = Recommender.seeds(history, 1)
        assertEquals(4, first.distinct().size)
        assertTrue(first.count { it in history.take(8) } >= 2)
        val second = Recommender.seeds(history, 1, first.map { it.id }.toSet())
        assertTrue(second.none { it in first })
    }

    @Test fun refreshingChangesTheSeeds() {
        assertTrue((1..10).map { s -> Recommender.seeds(history, s).map { it.id } }.distinct().size > 5)
    }

    @Test fun shortAndEmptyHistoriesWork() {
        assertTrue(Recommender.seeds(emptyList(), 1).isEmpty())
        assertEquals(listOf("a"), Recommender.seeds(listOf(video("a"), video("b", live = true)), 1).map { it.id })
    }

    @Test fun suggestionsLeadAndSourcesAreMixed() {
        val mixed = Recommender.mix(
            listOf(listOf(video("s1"), video("s3")), listOf(video("s2"), video("s4"))),
            listOf(video("f1")), listOf(video("p1")), emptySet(),
        )
        assertEquals(listOf("s1", "s2", "f1", "s3", "p1", "s4"), mixed.map { it.id })
    }

    @Test fun watchedShownAndRepeatedVideosAreLeftOut() {
        val mixed = Recommender.mix(listOf(listOf(video("a"), video("b"), video("c"), video("c"))), emptyList(), emptyList(), setOf("a"), setOf("b"))
        assertEquals(listOf("c"), mixed.map { it.id })
    }

    @Test fun oneChannelCannotFillTheFeed() {
        val mixed = Recommender.mix(listOf((1..9).map { video("v$it", "Same") }), emptyList(), listOf(video("other")), emptySet())
        assertEquals(3, mixed.count { it.channelName == "Same" })
        assertTrue(mixed.any { it.id == "other" })
    }

    @Test fun turningVideosDownQuietensTheirChannel() {
        val same = (1..9).map { video("v$it", "Same") }
        fun left(times: Int, following: List<VideoItem> = emptyList()) = Recommender.mix(
            listOf(same), following, emptyList(), emptySet(), turnedDown = same.take(times).map { TurnedDown(it.id, null, "Same") },
        ).map { it.id }
        assertEquals(listOf("v2", "v3"), left(1))
        assertEquals(listOf("v3"), left(2))
        assertEquals(emptyList<String>(), left(3))
        // Someone you follow is never silenced this way.
        assertEquals(1, left(5, listOf(video("new", "Same"))).size)
    }

    @Test fun aVideoWithNoChannelTurnsNothingElseDown() {
        val mixed = Recommender.mix(listOf(listOf(video("a", ""), video("b", ""))), emptyList(), emptyList(), emptySet(),
            turnedDown = listOf(TurnedDown("a"), TurnedDown("x"), TurnedDown("y"), TurnedDown("z")))
        assertEquals(listOf("b"), mixed.map { it.id })
    }
}
