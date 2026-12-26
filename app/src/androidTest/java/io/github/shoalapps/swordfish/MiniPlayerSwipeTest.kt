package io.github.shoalapps.swordfish

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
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

    /**
     * Moves a finger down through [steps] of the screen's height, 16 ms apart, then rests it for [rest] ms.
     * Unlike [flick], it can slow down before it lifts, as a real finger does.
     */
    private fun finger(steps: List<Float>, rest: Long, beforeLifting: () -> Unit = {}) {
        val at = compose.onNodeWithTag("playerVideo", useUnmergedTree = true).fetchSemanticsNode().boundsInWindow.center
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val began = SystemClock.uptimeMillis()
        fun touch(action: Int, y: Float) {
            val event = MotionEvent.obtain(began, SystemClock.uptimeMillis(), action, at.x, y, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            automation.injectInputEvent(event, true)
            event.recycle()
        }
        var y = at.y
        touch(MotionEvent.ACTION_DOWN, y)
        for (step in steps) {
            SystemClock.sleep(16)
            y += step * device.displayHeight
            touch(MotionEvent.ACTION_MOVE, y)
        }
        SystemClock.sleep(rest)
        beforeLifting()
        touch(MotionEvent.ACTION_UP, y)
    }

    /** It doesn't matter whether the video itself loads. */
    private fun openPlayer() {
        compose.runOnUiThread { vm.openUrl("https://www.youtube.com/watch?v=aqz-KE-bpKQ") }
        assertTrue("the player opened", reaches(1f))
        letOtherAppsWait(device)
    }

    @Test fun aSwipeThatSlowsBeforeLiftingStillCounts() {
        openPlayer()
        val slowing = listOf(0.03f, 0.03f, 0.02f, 0.015f, 0.004f, 0.001f)
        finger(slowing, rest = 110)
        assertTrue("shrank, but stopped at ${position()}", reaches(0f))
        finger(slowing.map { -it }, rest = 110)
        assertTrue("opened, but stopped at ${position()}", reaches(1f))
    }

    @Test fun thePlayerKeepsUpWithTheFinger() {
        openPlayer()
        var held = 1f
        finger(List(40) { 0.01f }, rest = 300) { held = position() }
        // The finger went 40% of the screen, and the player's whole way is a little less than the screen.
        assertTrue("the player had only gone to $held", held in 0.4f..0.66f)
        assertTrue("shrank, but stopped at ${position()}", reaches(0f))
    }

    @Test fun aShortFlickShrinksThePlayerAndOpensItAgain() {
        openPlayer()
        flick(down = true)
        assertTrue("shrank, but stopped at ${position()}", reaches(0f))
        flick(down = false)
        assertTrue("opened, but stopped at ${position()}", reaches(1f))
        assertFalse("opening it doesn't fill the screen", compose.runOnUiThread { vm.fullscreen })
    }

    @After fun closePlayer() { compose.runOnUiThread { vm.close() } }
}
