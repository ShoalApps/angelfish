package io.github.shoalapps.swordfish

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.shoalapps.swordfish.player.PlayerHolder
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test

/** Swiping down leaves full screen, except from the very top, which belongs to Android. */
class FullScreenSwipeTest : TubeTest() {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val vm get() = PlayerHolder.viewModel
    private fun fullscreen() = compose.runOnUiThread { vm.fullscreen }
    private fun swipeDown(from: Float) = device.swipe(
        device.displayWidth / 3, (device.displayHeight * from).toInt(), device.displayWidth / 3, (device.displayHeight * 0.8f).toInt(), 20,
    )

    private fun enter() {
        // It doesn't matter whether the video itself loads: the way out has to work either way.
        compose.runOnUiThread { vm.openUrl("https://www.youtube.com/watch?v=aqz-KE-bpKQ"); vm.fullscreen = true }
        val wide = runCatching { compose.waitUntil(10_000) { device.displayWidth > device.displayHeight } }
        assertTrue("the screen turned sideways", wide.isSuccess)
        Thread.sleep(1500)
    }

    @Test fun swipingDownLeavesFullScreen() {
        compose.runOnUiThread { AppGraph.store.updateSettings { it.copy(swipeGestures = false) } }
        enter()
        swipeDown(0.3f)
        compose.waitUntil(5_000) { !fullscreen() }
    }

    @Test fun swipingFromTheTopEdgeStaysInFullScreen() {
        compose.runOnUiThread { AppGraph.store.updateSettings { it.copy(swipeGestures = false) } }
        enter()
        swipeDown(0f)
        Thread.sleep(1000)
        assertTrue(fullscreen())
    }

    @Test fun withSwipeControlsOnASwipeStaysInFullScreen() {
        compose.runOnUiThread { AppGraph.store.updateSettings { it.copy(swipeGestures = true) } }
        try {
            enter()
            swipeDown(0.3f)
            Thread.sleep(1000)
            assertTrue(fullscreen())
        } finally {
            compose.runOnUiThread { AppGraph.store.updateSettings { it.copy(swipeGestures = false) } }
        }
    }

    @After fun closePlayer() { compose.runOnUiThread { vm.close() } }
}
