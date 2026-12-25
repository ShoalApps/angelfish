package io.github.shoalapps.swordfish

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.shoalapps.swordfish.data.VideoItem
import org.junit.Assert.assertTrue
import org.junit.Test

/** Swiping moves to the next Short, whether or not this one plays. */
class ShortsSwipeTest : TubeTest() {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val shorts = listOf("aqz-KE-bpKQ", "jNQXAC9IVRw", "dQw4w9WgXcQ", "9bZkp7q19f0", "kJQP7kiw5Fk").mapIndexed { i, id ->
        VideoItem(url = "https://www.youtube.com/watch?v=$id", id = id, title = "Test Short ${i + 1}", channelName = "Test", isShort = true)
    }

    private fun swipeUp(from: Float) {
        device.swipe(device.displayWidth / 2, (device.displayHeight * from).toInt(), device.displayWidth / 2, (device.displayHeight * 0.2f).toInt(), 20)
        compose.mainClock.advanceTimeBy(1_000)
    }

    private fun showing(title: String) = runCatching { compose.onNodeWithText(title).assertIsDisplayed() }.isSuccess

    /** Every Short and message in the app right now, with where it is, for when a test fails. */
    private fun state() = compose.onAllNodes(hasText("", substring = true)).fetchSemanticsNodes().joinToString("; ") { n ->
        n.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString() + " @" + n.boundsInRoot.top.toInt()
    }

    private fun expect(title: String, after: String) {
        val moved = runCatching { compose.waitUntil(5_000) { showing(title) } }.isSuccess
        assertTrue("$title after $after, but there is: ${if (moved) "" else state()}", moved)
    }

    private fun openShorts() {
        compose.runOnUiThread { AppGraph.shortsCache = shorts }
        tab("Shorts").performClick()
        waitForText("Test Short 1")
        // Time for YouTube to refuse, as it does on test machines, which puts a message over the Short.
        Thread.sleep(6_000)
    }

    @Test fun swipingUpMovesToTheNextShort() {
        openShorts()
        swipeUp(0.75f)
        expect("Test Short 2", "one swipe")
        swipeUp(0.75f)
        expect("Test Short 3", "two swipes")
    }

    @Test fun swipingOnTheMessageMovesToTheNextShort() {
        openShorts()
        swipeUp(0.5f)
        expect("Test Short 2", "a swipe on the message")
    }
}
