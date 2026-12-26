package io.github.shoalapps.swordfish

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import io.github.shoalapps.swordfish.data.Settings
import io.github.shoalapps.swordfish.player.PlayerHolder
import io.github.shoalapps.swordfish.player.Sound
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What you choose under Sound reaches the player straight away, and leaves it again. */
@OptIn(UnstableApi::class)
class SoundTest : TubeTest() {
    private fun set(change: (Settings) -> Settings) = compose.runOnUiThread { AppGraph.store.updateSettings(change) }
    private fun becomes(what: String, check: () -> Boolean) =
        assertTrue(what, runCatching { compose.waitUntil(5_000) { compose.runOnUiThread(check) } }.isSuccess)

    @Test fun silencesAreSkippedOnlyWhileYouWantThat() {
        becomes("off to begin with") { !PlayerHolder.player.skipSilenceEnabled }
        set { it.copy(skipSilence = true) }
        becomes("on") { PlayerHolder.player.skipSilenceEnabled }
        set { it.copy(skipSilence = false) }
        becomes("off again") { !PlayerHolder.player.skipSilenceEnabled }
    }

    @Test fun quietVideosGetLouderOnlyWhileYouWantThat() {
        compose.runOnUiThread { PlayerHolder.player }
        set { it.copy(volumeBoost = 2) }
        becomes("louder") { Sound.boosting }
        set { it.copy(volumeBoost = 0) }
        becomes("as it was") { !Sound.boosting }
    }

    @Test fun anUnknownChoiceChangesNothing() = assertEquals(0, Sound.gain(99))

    @After fun reset() = set { Settings() }
}
