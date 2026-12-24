package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistorySearchTest {
    private fun video(id: String, title: String, channel: String) =
        VideoItem(url = "https://youtu.be/$id", id = id, title = title, channelName = channel)

    private val history = listOf(
        video("a", "Otters at play", "River Diaries"),
        video("b", "Bread baking basics", "Home Kitchen"),
        video("c", "Night on the river", "Sky Watch"),
    )

    private fun ids(query: String) = searchHistory(history, query).map { it.id }

    @Test fun blankQueryKeepsEverythingInOrder() {
        assertEquals(listOf("a", "b", "c"), ids(""))
        assertEquals(listOf("a", "b", "c"), ids("   "))
    }

    @Test fun matchesTitleOrChannelIgnoringCase() {
        assertEquals(listOf("b"), ids("BREAD"))
        assertEquals(listOf("b"), ids("kitchen"))
        assertEquals(listOf("a", "c"), ids("  river "))
    }

    @Test fun everyWordHasToAppearSomewhere() {
        assertEquals(listOf("a"), ids("otters diaries"))
        assertTrue(ids("otters kitchen").isEmpty())
    }

    @Test fun emptyHistoryHasNoMatches() {
        assertTrue(searchHistory(emptyList(), "otters").isEmpty())
    }
}
