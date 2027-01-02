package io.github.shoalapps.swordfish

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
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

        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(5_000) { AppGraph.store.history.value.size == 2 }
        assertEquals("back where it was", listOf("bbbbbbbbbbb", "aaaaaaaaaaa"), AppGraph.store.history.value.map { it.id })

        compose.onNodeWithText("Clear history").performClick()
        waitForText("Clear history?")
        compose.onNodeWithText("Clear").performClick()
        waitForText("No history yet")
        assertTrue(AppGraph.store.history.value.isEmpty())
    }

    @Test fun aDayCanBeClearedOnItsOwn() {
        val old = System.currentTimeMillis() - 3 * 86_400_000L
        AppGraph.store.putBackInHistory(listOf(IndexedValue(0, video("ccccccccccc", "Old tides"))), mapOf("ccccccccccc" to old))
        AppGraph.store.addHistory(video("aaaaaaaaaaa", "Otters at play"))
        openHistory()
        waitForText("Today")
        waitForText("This week")

        compose.onNodeWithText("Clear history").performClick()
        waitForText("Clear history?")
        compose.onNode(hasText("Today") and isSelectable()).performClick()
        compose.onNodeWithText("Clear").performClick()
        waitFor(hasText("Old tides"))
        compose.waitUntil(5_000) { gone(hasText("Otters at play")) }
        assertEquals(mapOf("ccccccccccc" to old), AppGraph.store.historyTimes.value)
    }

    @Test fun severalVideosCanBeUsedTogether() {
        val ids = listOf("aaaaaaaaaaa", "bbbbbbbbbbb", "ccccccccccc")
        ids.zip(listOf("Otters at play", "Bread baking basics", "Old tides")).forEach { (id, title) -> AppGraph.store.addHistory(video(id, title)) }
        AppGraph.store.clearQueue()
        openHistory()

        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Otters at play"))
        compose.onNodeWithText("Otters at play").performTouchInput { longClick() }
        waitForDescription("Select all")
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Old tides"))
        compose.onNodeWithText("Old tides").performClick()
        compose.onNodeWithContentDescription("Add to queue").performClick()
        compose.waitForIdle()
        assertEquals("in the list's order", listOf("ccccccccccc", "aaaaaaaaaaa"), AppGraph.store.queue.value.map { it.id })
        assertTrue("Picking didn't end", gone(hasContentDescription("Select all")))

        compose.onNodeWithText("Old tides").performTouchInput { longClick() }
        waitForDescription("Select all")
        compose.onNodeWithContentDescription("Select all").performClick()
        compose.onNodeWithContentDescription("Remove from history").performClick()
        waitForText("No history yet")
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(5_000) { AppGraph.store.history.value.size == 3 }
        assertEquals(ids.reversed(), AppGraph.store.history.value.map { it.id })
        assertEquals(ids.toSet(), AppGraph.store.historyTimes.value.keys)

        waitForText("Old tides")
        compose.onNodeWithText("Old tides").performTouchInput { longClick() }
        waitForDescription("Select all")
        back()
        assertTrue("Back should only stop picking", gone(hasContentDescription("Select all")))
        compose.onNodeWithText("Clear history").assertExists()
        AppGraph.store.clearQueue()
    }

    @Test fun aYouTubeHistoryGoesInBetweenWhatIsHere() {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        AppGraph.store.putBackInHistory(listOf(IndexedValue(0, video("ccccccccccc", "Old tides"))), mapOf("ccccccccccc" to now - 3 * day))
        AppGraph.store.addHistory(video("aaaaaaaaaaa", "Otters at play"))
        val watched = AppGraph.store.historyTimes.value.getValue("aaaaaaaaaaa")
        fun record(id: String, title: String, at: Long) =
            """{"header":"YouTube","title":"Watched $title","titleUrl":"https://www.youtube.com/watch?v=$id","subtitles":[{"name":"Test channel"}],"time":"${java.time.Instant.ofEpochMilli(at)}"}"""
        val file = listOf(record("aaaaaaaaaaa", "Otters at play", now - 2 * day), record("bbbbbbbbbbb", "Bread baking basics", now - 2 * day), record("ddddddddddd", "Older still", now - 9 * day))
        val found = io.github.shoalapps.swordfish.data.WatchHistoryFile().read(file.joinToString(",", "[", "]").byteInputStream())

        assertEquals(2, AppGraph.store.importHistory(found))
        assertEquals(listOf("aaaaaaaaaaa", "bbbbbbbbbbb", "ccccccccccc", "ddddddddddd"), AppGraph.store.history.value.map { it.id })
        assertEquals("the phone's own time wins", watched, AppGraph.store.historyTimes.value["aaaaaaaaaaa"])
        assertEquals("the same file again adds nothing", 0, AppGraph.store.importHistory(found))

        openHistory()
        compose.onNodeWithContentDescription("Import YouTube history").performClick()
        waitForText("Choose file")
        back()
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
