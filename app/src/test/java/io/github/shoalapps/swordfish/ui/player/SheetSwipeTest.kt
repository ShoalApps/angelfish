package io.github.shoalapps.swordfish.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetSwipeTest {
    /** Moves [dp] in [ms], in steps of ten milliseconds. */
    private fun swipe(from: Float, dp: Float, ms: Long) = SheetSwipe().apply {
        start(from, 0)
        val steps = (ms / 10).toInt()
        repeat(steps) { move(dp / steps, (it + 1) * 10L) }
    }

    @Test fun aShortFlickIsEnough() {
        assertEquals(0f, swipe(1f, 40f, 80).target(0.94f, 85))
        assertEquals(1f, swipe(0f, -40f, 80).target(0.06f, 85))
    }

    @Test fun aSlowSwipeCarriesOnOnceItHasSetOff() {
        assertEquals(0f, swipe(1f, 100f, 1000).target(0.85f, 1200))
        assertEquals(1f, swipe(0f, -100f, 1000).target(0.15f, 1200))
    }

    @Test fun aSlowNudgeGoesBack() {
        assertEquals(1f, swipe(1f, 20f, 500).target(0.97f, 700))
        assertEquals(0f, swipe(0f, -20f, 500).target(0.03f, 700))
    }

    @Test fun aFingerThatSlowsBeforeLiftingStillCounts() {
        val down = SheetSwipe().apply { start(1f, 0); move(20f, 40); move(16f, 80); move(4f, 120); move(1f, 160) }
        assertEquals(0f, down.target(0.95f, 270))
        val up = SheetSwipe().apply { start(0f, 0); move(-20f, 40); move(-16f, 80); move(-4f, 120); move(-1f, 160) }
        assertEquals(1f, up.target(0.05f, 270))
    }

    @Test fun flickingBackChangesYourMind() {
        val s = swipe(1f, 300f, 600)
        repeat(5) { s.move(-12f, 610L + it * 10) }
        s.move(-12f, 700)
        assertEquals(1f, s.target(0.6f, 702))
    }

    @Test fun onlyAnOpenVideoFillsTheScreen() {
        assertTrue(swipe(1f, -80f, 80).fillsScreen(85))
        assertFalse(swipe(0f, -600f, 300).fillsScreen(305))
        assertFalse(swipe(1f, -80f, 80).fillsScreen(500))
    }
}
