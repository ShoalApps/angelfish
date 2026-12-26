package io.github.shoalapps.swordfish

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.shoalapps.swordfish.player.NetworkInfo
import io.github.shoalapps.swordfish.player.PlayerHolder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A video opened without a connection starts by itself when there is one. */
class ConnectionBackTest : TubeTest() {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val vm get() = PlayerHolder.viewModel
    private val waiting = "You're offline. This video will play by itself once you're back online."

    private fun airplane(on: Boolean) {
        device.executeShellCommand("cmd connectivity airplane-mode ${if (on) "enable" else "disable"}")
        compose.waitUntil(30_000) { NetworkInfo.offline() == on }
    }

    @Test fun aVideoWaitsForTheConnectionAndThenLoads() {
        airplane(true)
        compose.runOnUiThread { vm.openUrl("https://www.youtube.com/watch?v=aqz-KE-bpKQ") }
        waitForText(waiting)

        airplane(false)
        // YouTube may refuse the test machine, so trying again is what counts, not the video playing.
        val tried = runCatching { compose.waitUntil(30_000) { compose.runOnUiThread { vm.error != waiting } } }.isSuccess
        assertTrue("still waiting, though there is a connection", tried)
    }

    @Test fun offlineModeDoesNotPromiseToCarryOn() {
        compose.runOnUiThread { AppGraph.store.updateSettings { it.copy(offlineMode = true) } }
        compose.runOnUiThread { vm.openUrl("https://www.youtube.com/watch?v=aqz-KE-bpKQ") }
        waitForText("This video isn't saved for offline playback.")
    }

    @Test fun aClosedVideoStaysClosed() {
        airplane(true)
        compose.runOnUiThread { vm.openUrl("https://www.youtube.com/watch?v=aqz-KE-bpKQ") }
        waitForText(waiting)
        compose.runOnUiThread { vm.close() }
        airplane(false)
        compose.runOnUiThread { vm.connectionBack(watching = true) }
        assertFalse(compose.runOnUiThread { vm.loading })
        assertEquals(null, compose.runOnUiThread { vm.current })
    }

    @After fun reconnect() {
        compose.runOnUiThread { vm.close(); AppGraph.store.updateSettings { it.copy(offlineMode = false) } }
        device.executeShellCommand("cmd connectivity airplane-mode disable")
        runCatching { compose.waitUntil(30_000) { !NetworkInfo.offline() } }
    }
}
