package io.github.shoalapps.swordfish

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.ui.player.QueuePanel
import io.github.shoalapps.swordfish.ui.screens.LocalPlaylistScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The queue: dragging, removing with a way back, and keeping it as a playlist. */
@RunWith(AndroidJUnit4::class)
class QueuePanelTest {
    @get:Rule val compose = createComposeRule()
    private val store get() = AppGraph.store
    private fun video(id: String) = VideoItem("https://www.youtube.com/watch?v=$id", id, "Video $id", "Otters", durationSec = 60)
    private val ids get() = store.queue.value.map { it.id }

    @Before @After fun clear() {
        store.clearQueue()
        store.playlists.value.forEach { store.deletePlaylist(it.id) }
    }

    private fun show(count: Int) {
        store.queueCurrent(null)
        store.replaceQueue(List(count) { video("$it") })
        compose.setContent { MaterialTheme { QueuePanel(null, Modifier.fillMaxSize(), {}, {}, {}) } }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Video 0").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun drag(row: Int, downBy: Int) {
        val step = with(compose.density) { 76.dp.toPx() } * downBy / 10
        compose.onAllNodesWithTag("dragHandle", useUnmergedTree = true)[row].performTouchInput {
            down(center)
            // The first bit only tells the app that this is a drag.
            moveBy(Offset(0f, viewConfiguration.touchSlop * if (downBy > 0) 1 else -1))
            repeat(10) { moveBy(Offset(0f, step)) }
            up()
        }
        compose.waitForIdle()
    }

    @Test fun draggingChangesTheOrder() {
        show(4)
        drag(row = 0, downBy = 2)
        assertEquals(listOf("1", "2", "0", "3"), ids)
        drag(row = 3, downBy = -3)
        assertEquals(listOf("3", "1", "2", "0"), ids)
        drag(row = 0, downBy = -1)
        assertEquals("the first can't go higher", listOf("3", "1", "2", "0"), ids)
    }

    @Test fun aRemovedVideoGoesBackWhereItWas() {
        show(3)
        compose.onAllNodesWithContentDescription("Remove")[1].performClick()
        assertEquals(listOf("0", "2"), ids)
        compose.onNodeWithText("Undo").performClick()
        assertEquals(listOf("0", "1", "2"), ids)
    }

    @Test fun playlistsAreOrderedTheSameWay() {
        val id = store.createPlaylist("Rivers")!!
        repeat(3) { store.addToPlaylist(id, video("$it")) }
        fun listed() = store.playlists.value.single().items.map { it.id }
        compose.setContent { MaterialTheme { LocalPlaylistScreen(id, {}, {}) } }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Video 0").fetchSemanticsNodes().isNotEmpty() }
        drag(row = 0, downBy = 1)
        assertEquals(listOf("1", "0", "2"), listed())
        compose.onAllNodesWithContentDescription("More")[0].performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Remove from playlist").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Remove from playlist").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Undo").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(listOf("0", "2"), listed())
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntil(10_000) { listed() == listOf("1", "0", "2") }
    }

    @Test fun theQueueCanBecomeAPlaylist() {
        show(3)
        compose.onNodeWithText("Save as playlist").performClick()
        assertEquals(listOf("0", "1", "2"), store.playlists.value.single().items.map { it.id })
    }
}
