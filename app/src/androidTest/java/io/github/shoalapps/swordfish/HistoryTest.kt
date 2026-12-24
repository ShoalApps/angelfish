package io.github.shoalapps.swordfish

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.swordfish.data.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryTest : TubeTest() {
    private fun video(id: String, title: String) =
        VideoItem(url = "https://www.youtube.com/watch?v=$id", id = id, title = title, channelName = "Test channel")

    private fun openHistory() {
        tab("You").performClick()
        compose.onNodeWithTag("you-list").performScrollToNode(hasText("See all"))
        compose.onNodeWithText("See all").performClick()
        waitForText("Pause history")
    }

    @Test fun historyCanBeSearchedRemovedAndCleared() {
        AppGraph.store.addHistory(video("aaaaaaaaaaa", "Otters at play"))
        AppGraph.store.addHistory(video("bbbbbbbbbbb", "Bread baking basics"))
        openHistory()

        compose.onNode(hasSetTextAction()).performTextInput("otters")
        compose.waitForIdle()
        assertTrue("Search didn't filter", gone(hasText("Bread baking basics")))

        compose.onNodeWithContentDescription("More").performClick()
        waitForText("Remove from history")
        compose.onNodeWithText("Remove from history").performClick()
        waitForText("No matches")
        assertEquals(listOf("bbbbbbbbbbb"), AppGraph.store.history.value.map { it.id })

        compose.onNodeWithText("Clear history").performClick()
        waitForText("Clear history?")
        compose.onNodeWithText("Clear").performClick()
        waitForText("No history yet")
        assertTrue(AppGraph.store.history.value.isEmpty())
    }

    @Test fun pausedHistoryRecordsNothing() {
        openHistory()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Pause history"))
        compose.onNodeWithText("Pause history").performClick()
        compose.waitForIdle()
        assertTrue(AppGraph.store.settings.value.pauseHistory)

        AppGraph.store.addHistory(video("aaaaaaaaaaa", "Otters at play"))
        assertTrue(AppGraph.store.history.value.isEmpty())
    }
}
