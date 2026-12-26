package io.github.shoalapps.swordfish.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FillZoomTest {
    @Test fun aWideVideoGrowsJustEnoughToHideTheBars() {
        assertEquals(1.25f, fillScale(2000f, 900f, 16f / 9f), 0.001f)
        assertEquals(1.2f, fillScale(1600f, 1200f, 1.6f), 0.001f)
    }

    @Test fun aVideoThatFitsStaysAsItIs() = assertEquals(1f, fillScale(1600f, 900f, 16f / 9f), 0.001f)

    @Test fun anUprightVideoIsNotCutToAStrip() = assertEquals(1f, fillScale(2000f, 900f, 9f / 16f), 0f)

    @Test fun oddSizesAreLeftAlone() {
        assertEquals(1f, fillScale(0f, 900f, 1.7f), 0f)
        assertEquals(1f, fillScale(1600f, 900f, 0f), 0f)
        assertEquals(1f, fillScale(1600f, 900f, Float.NaN), 0f)
    }

    @Test fun aSmallPinchChangesNothing() {
        assertTrue(fillsAfterPinch(true, 0.97f))
        assertFalse(fillsAfterPinch(false, 1.03f))
        assertTrue(fillsAfterPinch(false, 1.4f))
        assertFalse(fillsAfterPinch(true, 0.7f))
    }
}
