package io.github.shoalapps.swordfish

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Picture-in-picture in the video's own shape. Android refuses shapes that are too long, with an exception. */
class SmallWindowTest : TubeTest() {
    private fun params(aspect: Float) = PictureInPictureParams.Builder().setAspectRatio(pipShape(aspect)).build()

    @Test fun theWindowTakesTheVideosShape() {
        val activity = compose.activity
        assumeTrue(activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE))
        // Nothing known yet, and videos far longer than Android allows either way.
        compose.runOnUiThread { listOf(0f, Float.NaN, .1f, 10f).forEach { activity.setPictureInPictureParams(params(it)) } }

        val tall = 9f / 16
        compose.runOnUiThread { assertTrue("No small window", activity.enterPictureInPictureMode(params(tall))) }
        var shape = 0f
        val end = System.currentTimeMillis() + 15_000
        while (System.currentTimeMillis() < end) {
            // Not through compose, which waits for a screen that is now in the small window.
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync {
                if (activity.isInPictureInPictureMode) activity.windowManager.currentWindowMetrics.bounds.let { shape = it.width().toFloat() / it.height() }
            }
            if (kotlin.math.abs(shape - tall) < .05f) break
            Thread.sleep(200)
        }
        compose.runOnUiThread { activity.finish() }
        // The next test must not start with the small window still on screen.
        val closed = System.currentTimeMillis() + 10_000
        while (!activity.isDestroyed && System.currentTimeMillis() < closed) Thread.sleep(100)
        assertTrue("The window's width is $shape of its height, not $tall", kotlin.math.abs(shape - tall) < .05f)
    }
}
