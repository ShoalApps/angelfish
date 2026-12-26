package io.github.shoalapps.swordfish

import io.github.shoalapps.swordfish.player.CaptionTrack
import io.github.shoalapps.swordfish.player.PlayerHolder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Captions you turn on are there on the next video too, and stay off once you turn them off. */
class CaptionsStayTest : TubeTest() {
    private val vm get() = PlayerHolder.viewModel

    /** A video with these captions. Their addresses lead nowhere, because only the choice matters here. */
    private fun video(vararg languages: String) = compose.runOnUiThread {
        vm.offerCaptions(languages.map { CaptionTrack(it, "http://localhost:9/$it", false) })
        vm.captionTrack?.language
    }

    @Test fun captionsFollowYouToTheNextVideo() {
        assertNull("off to begin with", video("English", "Spanish"))
        compose.runOnUiThread { vm.selectCaptions(vm.captionTracks.last()) }
        assertEquals("Spanish", video("English", "French", "Spanish"))

        compose.runOnUiThread { vm.toggleCaptions() }
        assertNull("off again", video("English", "Spanish"))
        compose.runOnUiThread { vm.toggleCaptions() }
        assertEquals("the button remembers the language", "Spanish", compose.runOnUiThread { vm.captionTrack?.language })
    }

    @After fun turnOff() { compose.runOnUiThread { vm.selectCaptions(null); vm.close() } }
}
