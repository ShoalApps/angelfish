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
        // Android explains full screen the first time, in a box that swallows every touch.
        device.executeShellCommand("settings put secure immersive_mode_confirmations confirmed")
        // It doesn't matter whether the video itself loads: the way out has to work either way.
        compose.runOnUiThread { vm.openUrl("https://www.youtube.com/watch?v=aqz-KE-bpKQ"); vm.fullscreen = true }
        val wide = runCatching { compose.waitUntil(10_000) { device.displayWidth > device.displayHeight } }
        assertTrue("the screen turned sideways", wide.isSuccess)
        // The test drives the app's clock, so it has to be told to draw the turned screen.
        compose.mainClock.advanceTimeBy(1_000)
        Thread.sleep(1000)
        compose.mainClock.advanceTimeBy(500)
        letOtherAppsWait(device)
    }

    private fun onScreen(): String = java.io.ByteArrayOutputStream().also { device.dumpWindowHierarchy(it) }.toString()
        .let { Regex("""(?:text|content-desc|package)="([^"]+)"""").findAll(it).map { m -> m.groupValues[1] }.distinct().joinToString(" | ") }

    @Test fun swipingDownLeavesFullScreen() {
        compose.runOnUiThread { AppGraph.store.updateSettings { it.copy(swipeGestures = false) } }
        enter()
        swipeDown(0.3f)
        val left = runCatching { compose.waitUntil(5_000) { !fullscreen() } }
        assertTrue("still in full screen, showing ${onScreen()}", left.isSuccess)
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
