package io.github.shoalapps.swordfish

import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.player.PlayerHolder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** A channel can have a speed of its own, which leaves the others alone. */
class ChannelSpeedTest : TubeTest() {
    private val vm get() = PlayerHolder.viewModel
    private fun video(id: String, channel: String) = VideoItem(
        "https://www.youtube.com/watch?v=$id", id, id, channel, channelUrl = "https://www.youtube.com/@$channel",
    )
    private fun open(id: String, channel: String) = compose.runOnUiThread { vm.open(video(id, channel)); vm.speed }

    @Test fun aChannelKeepsItsOwnSpeed() {
        // Offline, so that nothing here depends on YouTube.
        compose.runOnUiThread { AppGraph.store.updateSettings { it.copy(offlineMode = true) } }
        assertEquals(1f, open("talk0000001", "talks"))
        compose.runOnUiThread { vm.changeSpeed(1.5f); vm.keepChannelSpeed(true) }
        assertEquals("another channel", 1f, open("music000001", "music"))
        assertEquals("the same channel", 1.5f, open("talk0000002", "talks"))

        compose.runOnUiThread { vm.changeSpeed(2f) }
        assertEquals("changed for the channel", 2f, open("talk0000001", "talks"))

        compose.runOnUiThread { vm.keepChannelSpeed(false) }
        assertEquals("turned off", 1f, open("talk0000002", "talks"))
    }

    @After fun close() {
        compose.runOnUiThread {
            vm.close()
            AppGraph.store.updateSettings { it.copy(offlineMode = false, channelSpeeds = emptyMap()) }
        }
    }
}
