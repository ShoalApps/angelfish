package io.github.shoalapps.swordfish.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.shoalapps.common.ui.LocalisedText as Text
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.player.PlayerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Any more than this would cut off most of the picture, as with an upright video on a sideways screen. */
private const val MOST_ZOOM = 1.8f

/** How much bigger a video of this [aspect] has to be to leave no black bars, or 1 if it should stay as it is. */
fun fillScale(width: Float, height: Float, aspect: Float): Float {
    if (width <= 0f || height <= 0f || !(aspect > 0f)) return 1f
    val screen = width / height
    val scale = maxOf(screen / aspect, aspect / screen)
    return if (scale > MOST_ZOOM) 1f else scale
}

/** Whether the video fills the screen after a pinch that spread the fingers by [spread]. A small one changes nothing. */
fun fillsAfterPinch(before: Boolean, spread: Float): Boolean = when {
    spread > 1.08f -> true
    spread < 0.92f -> false
    else -> before
}

/** The video in full screen. Spread two fingers to fill the screen with it, and pinch to see all of it again. */
@Composable
fun FullscreenVideo(vm: PlayerViewModel, modifier: Modifier = Modifier, controls: @Composable BoxScope.() -> Unit) {
    val settings by AppGraph.store.settings.collectAsState()
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val most = fillScale(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), vm.aspect)
        val limit by rememberUpdatedState(most)
        val rest = if (settings.fillScreen) most else 1f
        val scope = rememberCoroutineScope()
        val scale = remember { Animatable(rest) }
        var pinching by remember { mutableStateOf(false) }
        var words by remember { mutableStateOf("") }
        var telling by remember { mutableStateOf(false) }
        LaunchedEffect(rest, pinching) { if (!pinching) scale.animateTo(rest) }
        LaunchedEffect(telling, words) { if (telling) { delay(1200); telling = false } }

        Box(
            Modifier.fillMaxSize().testTag("fullscreenVideo").pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val from = scale.value
                    var spread = 1f
                    var began = false
                    try {
                        do {
                            // Seen before the controls see it, so two fingers never count as a tap or a swipe.
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } > 1) { began = true; pinching = true }
                            if (began) {
                                spread *= event.calculateZoom()
                                val now = (from * spread).coerceIn(1f, limit)
                                scope.launch { scale.snapTo(now) }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        if (began) {
                            val before = AppGraph.store.settings.value.fillScreen
                            val after = fillsAfterPinch(before, spread)
                            if (after != before) {
                                AppGraph.store.updateSettings { it.copy(fillScreen = after) }
                                if (limit > 1f) {
                                    words = if (after) "Zoomed to fill" else "Original size"
                                    telling = true
                                }
                            }
                            pinching = false
                        }
                    }
                }
            },
        ) {
            VideoSurface(vm, Modifier.fillMaxSize(), zoom = { scale.value })
            controls()
        }
        AnimatedVisibility(telling, Modifier.align(Alignment.TopCenter).padding(top = 32.dp), enter = fadeIn(), exit = fadeOut()) {
            Text(
                words,
                color = Color.White,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}
