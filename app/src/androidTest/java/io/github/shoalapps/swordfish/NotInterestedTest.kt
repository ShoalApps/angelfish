package io.github.shoalapps.swordfish

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.swordfish.data.Entry
import io.github.shoalapps.swordfish.data.FeedFilter
import io.github.shoalapps.swordfish.data.Settings
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.ui.components.VideoCard
import io.github.shoalapps.swordfish.ui.screens.HiddenChannelsScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Turning a suggestion down, and changing your mind. */
@RunWith(AndroidJUnit4::class)
class NotInterestedTest {
    @get:Rule val compose = createComposeRule()
    private val store get() = AppGraph.store
    private val video = VideoItem("https://www.youtube.com/watch?v=aaaaaaaaaaa", "aaaaaaaaaaa", "Loud drums", "Drum Channel")

    @Before @After fun clear() {
        store.updateSettings { Settings() }
        store.clearTurnedDown()
    }

    private fun waitForText(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun turnDown() {
        compose.onNodeWithContentDescription("More").performClick()
        waitForText("Not interested")
        compose.onNodeWithText("Not interested").performScrollTo().performClick()
        waitForText("Got it. You'll see less like this.")
    }

    @Test fun aVideoTurnedDownLeavesFeedsButNotSearch() {
        compose.setContent { MaterialTheme { Column { VideoCard(video, {}, suggested = true) } } }
        waitForText("Loud drums")
        turnDown()
        compose.onNodeWithText("Loud drums").assertDoesNotExist()
        assertTrue(FeedFilter.apply(listOf(video)).isEmpty())
        assertEquals(1, FeedFilter.entries(listOf(Entry.Video(video))).size)

        compose.onNodeWithText("Undo").performClick()
        waitForText("Loud drums")
        assertEquals(listOf(video), FeedFilter.apply(listOf(video)))
    }

    @Test fun videosYouOpenedYourselfDoNotAsk() {
        compose.setContent { MaterialTheme { Column { VideoCard(video, {}) } } }
        waitForText("Loud drums")
        compose.onNodeWithContentDescription("More").performClick()
        waitForText("Add to queue")
        compose.onNodeWithText("Not interested").assertDoesNotExist()
    }

    @Test fun theyCanAllBeSuggestedAgain() {
        store.notInterested(video)
        compose.setContent { MaterialTheme { HiddenChannelsScreen {} } }
        waitForText("Videos you're not interested in")
        compose.onNodeWithText("Clear").performClick()
        compose.waitUntil(10_000) { store.turnedDown.value.isEmpty() }
    }
}
