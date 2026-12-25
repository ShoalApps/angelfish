package io.github.shoalapps.swordfish.data

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCacheTest {
    private fun video(id: String) = VideoItem(url = "https://www.youtube.com/watch?v=$id", id = id, title = id, channelName = "c")
    private fun ids(list: List<VideoItem>) = list.map { it.id }

    @Test fun savedVideosAreOnlyForTheSameFeedAndADay() {
        val saved = SavedHome(7, 1_000, listOf(video("a")))
        assertTrue(saved.usable(7, 1_000 + SavedHome.MAX_AGE_MS))
        assertFalse(saved.usable(8, 2_000))
        assertFalse(saved.usable(7, 1_001 + SavedHome.MAX_AGE_MS))
        assertFalse("the clock went back", saved.usable(7, 500))
        assertFalse(SavedHome(7, 1_000, emptyList()).usable(7, 2_000))
    }

    @Test fun newVideosTakeOverAtTheTopAndFollowOnFurtherDown() {
        val saved = listOf(video("a"), video("b"))
        val fresh = listOf(video("c"), video("b"), video("d"))
        assertEquals(listOf("c", "b", "d"), ids(HomeCache.merge(saved, fresh, scrolled = false)))
        assertEquals(listOf("a", "b", "c", "d"), ids(HomeCache.merge(saved, fresh, scrolled = true)))
    }

    @Test fun savedHomeSurvivesBeingWritten() {
        val saved = SavedHome(7, 1_000, listOf(video("a")), listOf(video("s").copy(isShort = true)))
        assertEquals(saved, json.decodeFromString<SavedHome>(json.encodeToString(saved)))
    }
}
