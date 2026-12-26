package io.github.shoalapps.swordfish

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.player.NetworkInfo
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test

/** Swiping moves to the next Short, whether or not this one plays. */
class ShortsSwipeTest : TubeTest() {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    /** Made-up ids, new for each test, so nothing fetched while there was a connection can be reused. */
    private val shorts = List(5) { i ->
        val id = "t%05dxxxx%d".format(System.nanoTime() % 100_000, i)
        VideoItem(url = "https://www.youtube.com/watch?v=$id", id = id, title = "Test Short ${i + 1}", channelName = "Test", isShort = true)
    }

    private fun swipeUp(from: Float) {
        letOtherAppsWait(device)
        device.swipe(device.displayWidth / 2, (device.displayHeight * from).toInt(), device.displayWidth / 2, (device.displayHeight * 0.2f).toInt(), 20)
        compose.mainClock.advanceTimeBy(1_000)
    }

    private fun title(number: Int) = hasText("Test Short $number")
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
        // Without a connection the feed always behaves the same: every Short stays, with a message over it.
        // With one, YouTube decides. A Short it calls unavailable is taken out, and the next moves up.
        device.executeShellCommand("cmd connectivity airplane-mode enable")
        compose.waitUntil(15_000) { NetworkInfo.offline() }
        compose.runOnUiThread { AppGraph.shortsCache = shorts }
        tab("Shorts").performClick()
        waitFor(title(1))
        val told = runCatching { waitFor(hasText("Try again"), 20_000) }.isSuccess
        assertTrue("a message about the connection, but there is: ${if (told) "" else state()}", told)
    }

    @After fun reconnect() {
        device.executeShellCommand("cmd connectivity airplane-mode disable")
        runCatching { compose.waitUntil(20_000) { !NetworkInfo.offline() } }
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
