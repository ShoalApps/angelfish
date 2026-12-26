package io.github.shoalapps.swordfish.ui.player

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced

/**
 * Drags the player up and down. The video moves and shrinks under the finger, so the finger is measured
 * against the screen, which stays still, and by the time of each touch rather than of the frame that
 * handles it, which can come late on a slow phone.
 *
 * [onMove] gets each step in pixels. [onEnd] gets the time the finger left, on the clock [swipe] uses.
 */
@Composable
fun Modifier.sheetDrag(swipe: SheetSwipe, position: () -> Float, onMove: (Float) -> Unit, onEnd: (Long) -> Unit): Modifier {
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val from by rememberUpdatedState(position)
    val move by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)
    return onPlaced { place[0] = it }.pointerInput(swipe) {
        fun onScreen(at: Offset): Float = place[0]?.takeIf { it.isAttached }?.localToRoot(at)?.y ?: at.y
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var last = onScreen(down.position)
            var beyond = 0f
            val first = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                change.consume()
                beyond = over
            } ?: return@awaitEachGesture

            var finger = first.id
            var time = first.uptimeMillis
            swipe.start(from(), down.uptimeMillis)
            try {
                val began = onScreen(first.position)
                swipe.move((began - last).toDp().value, time)
                move(beyond)
                last = began
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == finger } ?: break
                    time = change.uptimeMillis
                    if (change.changedToUpIgnoreConsumed()) {
                        // Another finger still down carries on from where it is.
                        val other = event.changes.firstOrNull { it.pressed } ?: break
                        finger = other.id
                        last = onScreen(other.position)
                        continue
                    }
                    if (change.isConsumed) break
                    val now = onScreen(change.position)
                    swipe.move((now - last).toDp().value, time)
                    move(now - last)
                    last = now
                    change.consume()
                }
            } finally {
                // Also when the page changes under the finger, so the player never rests halfway.
                end(time)
            }
        }
    }
}
