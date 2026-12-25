package io.github.shoalapps.swordfish

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.swordfish.player.Chapter
import io.github.shoalapps.swordfish.player.SeekFrameSet
import io.github.shoalapps.swordfish.player.SeekFrames
import io.github.shoalapps.swordfish.ui.player.SeekBar
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Dragging the seek bar shows the picture of the moment under your finger, and letting go goes there. */
@RunWith(AndroidJUnit4::class)
class SeekPreviewTest {
    @get:Rule val compose = createComposeRule()
    private val sheet = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "sheet-${System.nanoTime()}.png")

    @After fun clean() { sheet.delete() }

    /** Red and green on the first row, blue and yellow on the second. */
    private fun frames(): SeekFrames {
        val bitmap = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        listOf(android.graphics.Color.RED, android.graphics.Color.GREEN, android.graphics.Color.BLUE, android.graphics.Color.YELLOW).forEachIndexed { i, c ->
            val x = i % 2 * 160
            val y = i / 2 * 90
            canvas.drawRect(Rect(x, y, x + 160, y + 90), Paint().apply { color = c })
        }
        sheet.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val set = SeekFrameSet(listOf("file://${sheet.absolutePath}"), 160, 90, 4, 25_000, 2, 2)
        return SeekFrames(set, set)
    }

    private fun pictureColour(): Color {
        val map = compose.onNodeWithTag("seekPreview").captureToImage().toPixelMap()
        return map[map.width / 2, map.height / 2]
    }

    @Test fun thePictureFollowsYourFinger() {
        val pictures = frames()
        var landed = -1L
        compose.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxWidth().padding(top = 300.dp).testTag("bar")) {
                    SeekBar(0, 100_000, 0, emptyList(), listOf(Chapter("Beginning", 0, null), Chapter("Ending", 60_000, null)),
                        onSeek = { landed = it }, onDragging = {}, frames = pictures)
                }
            }
        }
        val bar = compose.onNodeWithTag("bar")
        bar.performTouchInput { down(centerLeft); moveTo(center.copy(x = width * 0.2f)); moveTo(center.copy(x = width * 0.35f)) }
        compose.waitUntil(5_000) { pictureColour() == Color.Green }
        compose.onNodeWithText("Beginning", substring = true).assertExists()
        bar.performTouchInput { moveTo(center.copy(x = width * 0.85f)) }
        compose.waitUntil(5_000) { pictureColour() == Color.Yellow }
        compose.onNodeWithText("Ending", substring = true).assertExists()
        bar.performTouchInput { up() }
        compose.waitForIdle()
        assertTrue("landed at $landed", landed in 84_000..86_000)
        assertTrue(compose.onAllNodesWithTag("seekPreview").fetchSemanticsNodes().isEmpty())
    }
}
