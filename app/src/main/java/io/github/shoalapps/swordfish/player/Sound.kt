package io.github.shoalapps.swordfish.player

import android.media.audiofx.LoudnessEnhancer
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import io.github.shoalapps.swordfish.AppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Keeps the player's sound the way you set it: silences skipped, and quiet videos made louder. */
@OptIn(UnstableApi::class)
object Sound {
    /** What the choices add, in hundredths of a decibel. The effect holds loud parts back, so they don't crackle. */
    val BOOSTS = listOf("Off" to 0, "Louder" to 600, "Much louder" to 1200)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var effect: LoudnessEnhancer? = null
    private var effectSession = C.AUDIO_SESSION_ID_UNSET

    /** Whether quiet videos are being made louder now. Some phones don't have the effect. */
    val boosting: Boolean get() = effect != null

    fun gain(choice: Int): Int = (BOOSTS.getOrNull(choice) ?: BOOSTS[0]).second

    /** Call once, when the player is made. It lives as long as the app does. */
    fun follow(player: ExoPlayer) {
        val settings = AppGraph.store.settings
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) = boost(audioSessionId, gain(settings.value.volumeBoost))
        })
        scope.launch {
            settings.map { it.skipSilence to it.volumeBoost }.distinctUntilChanged().collect { (skip, choice) ->
                player.skipSilenceEnabled = skip
                boost(player.audioSessionId, gain(choice))
            }
        }
    }

    private fun boost(session: Int, gain: Int) {
        if (gain == 0 || session != effectSession) {
            effect?.let { old -> runCatching { old.release() } }
            effect = null
            effectSession = C.AUDIO_SESSION_ID_UNSET
        }
        if (gain == 0 || session == C.AUDIO_SESSION_ID_UNSET) return
        runCatching {
            val on = effect ?: LoudnessEnhancer(session)
            on.setTargetGain(gain)
            on.setEnabled(true)
            effect = on
            effectSession = session
        }
    }
}
