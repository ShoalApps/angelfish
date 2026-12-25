package io.github.shoalapps.swordfish

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.shoalapps.swordfish.data.VideoItem
import org.junit.Assert.assertTrue
import org.junit.Test

/** Swiping moves to the next Short, whether or not this one plays. */
class ShortsSwipeTest : TubeTest() {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    /** Ids with a part of their real titles, which take over from ours if YouTube does answer. */
    private val videos = listOf(
        "aqz-KE-bpKQ" to "Big Buck Bunny", "jNQXAC9IVRw" to "Me at the zoo", "dQw4w9WgXcQ" to "Never Gonna Give You Up",
        "9bZkp7q19f0" to "GANGNAM", "kJQP7kiw5Fk" to "Despacito",
    )
    private val shorts = videos.mapIndexed { i, (id, _) ->
        VideoItem(url = "https://www.youtube.com/watch?v=$id", id = id, title = "Test Short ${i + 1}", channelName = "Test", isShort = true)
    }

    private fun swipeUp(from: Float) {
        letOtherAppsWait(device)
        device.swipe(device.displayWidth / 2, (device.displayHeight * from).toInt(), device.displayWidth / 2, (device.displayHeight * 0.2f).toInt(), 20)
        compose.mainClock.advanceTimeBy(1_000)
    }

    private fun title(number: Int) = hasText("Test Short $number") or hasText(videos[number - 1].second, substring = true)
    private fun showing(number: Int) = runCatching { compose.onNode(title(number)).assertIsDisplayed() }.isSuccess

    /** Every Short and message in the app right now, with where it is, for when a test fails. */
    private fun state() = compose.onAllNodes(hasText("", substring = true)).fetchSemanticsNodes().joinToString("; ") { n ->
        n.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString() + " @" + n.boundsInRoot.top.toInt()
    }

    private fun expect(number: Int, after: String) {
        val moved = runCatching { compose.waitUntil(5_000) { showing(number) } }.isSuccess
        assertTrue("Short $number after $after, but there is: ${if (moved) "" else state()}", moved)
    }

    private fun openShorts() {
        compose.runOnUiThread { AppGraph.shortsCache = shorts }
        tab("Shorts").performClick()
        waitFor(title(1))
        // Time for YouTube to refuse, as it does on test machines, which puts a message over the Short.
        Thread.sleep(6_000)
    }

    @Test fun swipingUpMovesToTheNextShort() {
        openShorts()
        swipeUp(0.75f)
        expect(2, "one swipe")
        swipeUp(0.75f)
        expect(3, "two swipes")
    }

    @Test fun swipingOnTheMessageMovesToTheNextShort() {
        openShorts()
        swipeUp(0.5f)
        expect(2, "a swipe on the message")
    }
}
