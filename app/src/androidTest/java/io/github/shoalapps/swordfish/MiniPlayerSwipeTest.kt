package io.github.shoalapps.swordfish

import androidx.compose.ui.test.onNodeWithTag
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.shoalapps.swordfish.player.PlayerHolder
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A short flick is enough to shrink the player or to open it again. */
class MiniPlayerSwipeTest : TubeTest() {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val vm get() = PlayerHolder.viewModel
    private fun position() = compose.runOnUiThread { vm.expand.value }
    private fun reaches(place: Float) = runCatching { compose.waitUntil(8_000) { kotlin.math.abs(position() - place) < 0.01f } }.isSuccess

    /** Flicks a tenth of the screen from the middle of the video. */
    private fun flick(down: Boolean) {
        val at = compose.onNodeWithTag("playerVideo", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow.center
        val far = device.displayHeight / 10 * if (down) 1 else -1
        device.swipe(at.x.toInt(), at.y.toInt(), at.x.toInt(), at.y.toInt() + far, 12)
    }

    @Test fun aShortFlickShrinksThePlayerAndOpensItAgain() {
        // It doesn't matter whether the video itself loads.
        compose.runOnUiThread { vm.openUrl("https://www.youtube.com/watch?v=aqz-KE-bpKQ") }
        assertTrue("the player opened", reaches(1f))
        letOtherAppsWait(device)
        flick(down = true)
        assertTrue("shrank, but stopped at ${position()}", reaches(0f))
        flick(down = false)
        assertTrue("opened, but stopped at ${position()}", reaches(1f))
        assertFalse("opening it doesn't fill the screen", compose.runOnUiThread { vm.fullscreen })
    }

    @After fun closePlayer() { compose.runOnUiThread { vm.close() } }
}
