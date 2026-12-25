package io.github.shoalapps.swordfish.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkPaceTest {
    private val hd = 2_500_000L
    private fun target(speed: Long, metered: Boolean = false, saving: Boolean = false, low: Boolean = false, stalled: Boolean = false) =
        NetworkPace.targetSeconds(speed, hd, metered, saving, low, stalled)

    @Test fun theFasterTheConnectionTheLessIsHeld() {
        assertEquals(40, target(hd * 10))
        assertEquals(50, target(hd * 4))
        assertEquals(75, target(hd * 2))
        assertEquals(120, target(hd))
    }

    @Test fun aRecentStallMeansHoldingMore() {
        assertEquals(60, target(hd * 10, stalled = true))
        assertEquals(120, target(hd, stalled = true))
    }

    @Test fun meteredDataIsOnlySpentAheadWhenNeeded() {
        assertEquals(30, target(hd * 2, metered = true))
        assertEquals(120, target(hd, metered = true))
        assertEquals(20, target(hd, metered = true, saving = true))
    }

    @Test fun lowMemoryCapsItAndItStaysInBounds() {
        assertEquals(30, target(hd, low = true))
        assertEquals(20, target(hd * 100, saving = true))
        assertEquals(120, NetworkPace.targetSeconds(0, 0, false, false, false, false))
    }

    @Test fun fetchingRestsThenResumesBeforeRunningLow() {
        assertEquals(10, NetworkPace.resumeSeconds(15))
        assertEquals(72, NetworkPace.resumeSeconds(120))
        listOf(15, 20, 30, 40, 50, 60, 75, 120).forEach { assertTrue(NetworkPace.resumeSeconds(it) < it) }
    }

    @Test fun playbackOnlyStartsEarlyWithPlentyOfSpeed() {
        assertTrue(NetworkPace.canStartEarly(hd * 4, hd, 500, false))
        assertTrue(!NetworkPace.canStartEarly(hd * 4, hd, 100, false))
        assertTrue(!NetworkPace.canStartEarly(hd * 2, hd, 500, false))
        // Having just run out, it waits for a proper amount.
        assertTrue(!NetworkPace.canStartEarly(hd * 4, hd, 500, true))
    }

    @Test fun aStrugglingVideoDropsToAQualityThatFits() {
        val options = listOf(1080 to 4_000_000L, 720 to 2_000_000L, 480 to 1_000_000L, 360 to 600_000L, 144 to 100_000L)
        assertEquals(720, NetworkPace.lowerQuality(1080, options, 3_000_000))
        assertEquals(480, NetworkPace.lowerQuality(1080, options, 1_500_000))
        // Nothing fits: the lowest that is still worth watching, and never one above the current one.
        assertEquals(360, NetworkPace.lowerQuality(1080, options, 100_000))
        assertEquals(480, NetworkPace.lowerQuality(720, options, 50_000_000))
        assertEquals(null, NetworkPace.lowerQuality(360, options, 100_000))
    }

    @Test fun preloadingFollowsTheConnectionAndStopsDuringPlayback() {
        assertEquals(3, NetworkPace.preloadCount(hd * 5, false, false, false))
        assertEquals(2, NetworkPace.preloadCount(hd * 2, false, false, false))
        assertEquals(1, NetworkPace.preloadCount(hd * 5, true, false, false))
        assertEquals(0, NetworkPace.preloadCount(hd / 2, false, false, false))
        assertEquals(0, NetworkPace.preloadCount(hd * 5, false, true, false))
        assertEquals(0, NetworkPace.preloadCount(hd * 5, false, false, true))
    }

    @Test fun downloadsLeaveRoomForTheVideo() {
        assertTrue(NetworkPace.hasRoomForDownload(hd * 3, hd))
        assertTrue(!NetworkPace.hasRoomForDownload(hd * 2, hd))
        assertEquals(hd * 8, NetworkPace.downloadLimitBps(hd * 10, hd))
        // A slow line keeps most of itself for the video, and never goes to nothing.
        assertEquals(hd / 4, NetworkPace.downloadLimitBps(hd, hd))
        assertEquals(250_000L, NetworkPace.downloadLimitBps(500_000, hd))
    }
}
