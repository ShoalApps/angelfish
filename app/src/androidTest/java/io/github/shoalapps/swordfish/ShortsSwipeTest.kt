package io.github.shoalapps.swordfish

import androidx.compose.ui.test.assertIsDisplayed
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

    @Test fun swipingUpMovesToTheNextShort() {
        compose.runOnUiThread { AppGraph.shortsCache = shorts }
        tab("Shorts").performClick()
        waitForText("Test Short 1")
        // Time for YouTube to refuse, as it does on test machines, which puts a message over the Short.
        Thread.sleep(6_000)
        swipeUp(0.75f)
        assertTrue("the second Short after a swipe", runCatching { compose.waitUntil(5_000) { showing("Test Short 2") } }.isSuccess)
        // Starting on the message itself has to work too.
        swipeUp(0.5f)
        assertTrue("the third Short after a swipe over the message", runCatching { compose.waitUntil(5_000) { showing("Test Short 3") } }.isSuccess)
    }
}
