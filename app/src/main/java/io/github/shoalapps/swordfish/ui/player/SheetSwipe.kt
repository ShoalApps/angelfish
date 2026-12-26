package io.github.shoalapps.swordfish.ui.player

import kotlin.math.abs

/**
 * Follows one swipe on the player and says where it should come to rest.
 * Distances are in dp and grow downwards; positions are 0 for the mini player and 1 for the open one.
 */
class SheetSwipe {
    private var startedAt = 0f
    private var startTime = 0L
    private var moved = 0f
    private val recent = ArrayDeque<Pair<Long, Float>>()

    fun start(position: Float, now: Long) {
        startedAt = position
        startTime = now
        moved = 0f
        recent.clear()
        recent.addLast(now to 0f)
    }

    fun move(delta: Float, now: Long) {
        moved += delta
        recent.addLast(now to moved)
        while (recent.size > 2 && now - recent.first().first > WINDOW_MS) recent.removeFirst()
    }

    /** In dp a second. A finger that stopped before letting go has none. */
    fun speed(now: Long): Float {
        val kept = recent.filter { now - it.first <= WINDOW_MS }
        if (kept.size < 2) return 0f
        return (kept.last().second - kept.first().second) * 1000f / (now - kept.first().first).coerceAtLeast(1L)
    }

    /**
     * A flick goes the way it was thrown, and so does any short, quick swipe, because a finger often slows
     * down just before it lifts. A slower swipe carries on once it has clearly set off.
     */
    fun target(position: Float, now: Long): Float {
        val speed = speed(now)
        return when {
            abs(speed) > FLICK -> if (speed > 0) 0f else 1f
            now - startTime < QUICK_MS && abs(moved) > QUICK_DISTANCE -> if (moved > 0) 0f else 1f
            abs(moved) > SET_OFF -> if (moved > 0) 0f else 1f
            else -> if (position > 0.5f) 1f else 0f
        }
    }

    /** Swiping up on a video that was already open fills the screen. */
    fun fillsScreen(now: Long) = startedAt >= 0.99f && speed(now) < -FILL_SCREEN

    private companion object {
        const val WINDOW_MS = 100L
        const val FLICK = 150f
        const val QUICK_MS = 400L
        const val QUICK_DISTANCE = 24f
        const val SET_OFF = 56f
        const val FILL_SCREEN = 340f
    }
}
