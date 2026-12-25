package io.github.shoalapps.swordfish.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas as ImageCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import io.github.shoalapps.swordfish.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** How long the opening takes. It never waits for the network: Home loads underneath it. */
private const val OPENING_MS = 750

/**
 * Opening animation: the cuttlefish from Android's launch screen blinks, gathers itself and jets
 * off, and the ink it leaves behind opens onto Home.
 */
@Composable
fun IntroOverlay() {
    var shown by rememberSaveable { mutableStateOf(true) }
    if (!shown) {
        LaunchedEffect(Unit) { StartupState.opened = true }
        return
    }
    val time = remember { Animatable(0f) }
    // The same size as on the launch screen (72 units across its 288dp icon), so one becomes the other.
    val unit = with(LocalDensity.current) { 4.dp.toPx() }
    val fish = remember(unit) {
        val began = android.os.SystemClock.uptimeMillis()
        android.util.Log.i("StartTrial", "intro ${began - android.os.Process.getStartUptimeMillis()}")
        (if (StartupState.trial == "nofish") null else Cuttlefish(unit)).also {
            android.util.Log.i("StartTrial", "fish took ${android.os.SystemClock.uptimeMillis() - began}")
        }
    }
    val surface = MaterialTheme.colorScheme.surface
    val primary = MaterialTheme.colorScheme.primary
    val launchScreen = colorResource(R.color.splash_cuttle)
    LaunchedEffect(Unit) {
        // The first frames also build Home, so the clock starts once they are out of the way.
        repeat(2) { withFrameNanos { } }
        time.animateTo(1f, tween(OPENING_MS, easing = LinearEasing))
        shown = false
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = time.value
        if (fish == null) drawRect(surface) else drawOpening(t, fish, surface, lerp(launchScreen, primary, part(t, 0f, 0.3f)))
    }
}

/**
 * The app icon's cuttlefish in pieces that move, in the icon's own 108 unit grid. Each piece is
 * drawn into a small picture once: curves drawn straight to the screen slow down the first frame.
 */
private class Cuttlefish(val unit: Float) {
    private fun picture(vararg paths: String): ImageBitmap {
        val image = ImageBitmap((WIDTH * unit).roundToInt(), (HEIGHT * unit).roundToInt())
        val paint = Paint()
        ImageCanvas(image).apply {
            scale(unit, unit)
            translate(-LEFT, -TOP)
            paths.forEach { drawPath(PathParser().parsePathString(it).toPath(), paint) }
        }
        return image
    }
    val body = picture(
        "M54,35.64C59.76,35.64 63.36,41.04 63.36,46.8C63.36,50.36 61.59,53.19 57.98,54.34C56.83,54.12 55.5,54 54,54C52.5,54 51.17,54.12 50.02,54.34C46.41,53.19 44.64,50.36 44.64,46.8C44.64,41.04 48.24,35.64 54,35.64Z",
        "M54,55.44C59.94,55.44 62.64,57.6 62.64,60.48C62.64,60.94 62.58,61.37 62.47,61.77C62.49,61.87 62.53,61.96 62.58,62.04C62.93,62.62 63.4,63.14 63.83,63.55C64.27,63.95 64.78,64.26 65.19,64.45C65.6,64.65 65.99,64.72 66.3,64.73C66.62,64.73 66.85,64.72 67.09,64.48C67.34,64.25 67.45,63.65 67.79,63.31C68.14,62.96 68.79,62.32 69.17,62.39C69.56,62.47 70.12,63.12 70.09,63.77C70.06,64.43 69.55,65.67 69,66.31C68.45,66.95 67.58,67.42 66.78,67.63C65.97,67.83 65.03,67.74 64.19,67.53C63.34,67.32 62.47,66.9 61.69,66.36C61,65.89 60.31,65.29 59.72,64.59C59.38,64.74 59.03,64.86 58.64,64.97C58.73,65.42 58.85,65.84 58.98,66.23C59.17,66.81 59.43,67.34 59.69,67.77C59.96,68.2 60.26,68.55 60.57,68.82C60.89,69.09 61.2,69.28 61.58,69.38C61.76,69.43 61.95,69.41 62.15,69.4C62.37,69.38 62.61,69.36 62.86,69.44C63.31,69.58 64.2,69.86 64.3,70.24C64.41,70.61 64.02,71.39 63.5,71.68C62.98,71.98 61.92,72.06 61.16,71.99C60.41,71.92 59.63,71.65 58.96,71.27C58.29,70.9 57.67,70.36 57.13,69.75C56.59,69.14 56.12,68.41 55.73,67.64C55.4,66.98 55.12,66.26 54.89,65.5C54.6,65.51 54.3,65.52 54,65.52C53.7,65.52 53.4,65.51 53.11,65.5C52.88,66.26 52.6,66.98 52.27,67.64C51.88,68.41 51.41,69.14 50.87,69.75C50.33,70.36 49.71,70.9 49.04,71.27C48.37,71.65 47.59,71.92 46.84,71.99C46.08,72.06 45.02,71.98 44.5,71.68C43.98,71.39 43.59,70.61 43.7,70.24C43.8,69.86 44.69,69.58 45.14,69.44C45.39,69.36 45.63,69.38 45.85,69.4C46.05,69.41 46.24,69.43 46.42,69.38C46.8,69.28 47.11,69.09 47.43,68.82C47.74,68.55 48.04,68.2 48.31,67.77C48.57,67.34 48.83,66.81 49.02,66.23C49.15,65.84 49.27,65.42 49.36,64.97C48.97,64.86 48.62,64.74 48.28,64.59C47.69,65.29 47,65.89 46.31,66.36C45.53,66.9 44.66,67.32 43.81,67.53C42.97,67.74 42.03,67.83 41.22,67.63C40.42,67.42 39.55,66.95 39,66.31C38.45,65.67 37.94,64.43 37.91,63.77C37.88,63.12 38.44,62.47 38.83,62.39C39.21,62.32 39.86,62.96 40.21,63.31C40.55,63.65 40.66,64.25 40.91,64.48C41.15,64.72 41.38,64.73 41.7,64.73C42.01,64.72 42.4,64.65 42.81,64.45C43.22,64.26 43.73,63.95 44.17,63.55C44.6,63.14 45.07,62.62 45.42,62.04C45.47,61.96 45.51,61.87 45.53,61.77C45.42,61.37 45.36,60.94 45.36,60.48C45.36,57.6 48.06,55.44 54,55.44Z",
    )
    val rightFin = picture("M62.29,53.8C64.07,52.11 64.98,49.72 64.98,46.8C64.98,43.18 63.69,39.57 61.36,37.08C62.73,37.18 64.53,38.21 65.34,38.88C66.39,39.75 65.94,41.4 66.6,42.48C67.26,43.56 69.03,44.25 69.3,45.36C69.45,45.98 69.13,46.67 68.8,47.39C68.53,47.97 68.26,48.57 68.22,49.14C68.18,49.7 68.38,50.34 68.58,50.96C68.84,51.78 69.08,52.57 68.76,53.1C68.19,54.03 66.36,55.02 64.8,54.72C64.1,54.59 63.19,54.27 62.29,53.8Z")
    val leftFin = picture("M46.64,37.08C44.31,39.57 43.02,43.18 43.02,46.8C43.02,49.72 43.93,52.11 45.71,53.8C44.81,54.27 43.9,54.59 43.2,54.72C41.64,55.02 39.81,54.03 39.24,53.1C38.92,52.57 39.16,51.78 39.42,50.96C39.62,50.34 39.82,49.7 39.78,49.14C39.74,48.57 39.47,47.97 39.2,47.39C38.87,46.67 38.55,45.98 38.7,45.36C38.97,44.25 40.74,43.56 41.4,42.48C42.06,41.4 41.61,39.75 42.66,38.88C43.47,38.21 45.27,37.18 46.64,37.08Z")
    val eyes = picture(
        "M49.77,57.96C48.63,57.96 47.7,59.01 47.7,60.3C47.7,61.59 48.63,62.64 49.77,62.64C50.91,62.64 51.84,61.59 51.84,60.3C51.84,59.01 50.91,57.96 49.77,57.96Z",
        "M58.23,57.96C57.09,57.96 56.16,59.01 56.16,60.3C56.16,61.59 57.09,62.64 58.23,62.64C59.37,62.64 60.3,61.59 60.3,60.3C60.3,59.01 59.37,57.96 58.23,57.96Z",
    )
    val pupils = picture(
        "M50.49,58.72C50.86,58.72 51.16,59.03 51.16,59.4C51.16,59.77 50.86,60.08 50.49,60.08C50.12,60.08 49.81,59.77 49.81,59.4C49.81,59.03 50.12,58.72 50.49,58.72Z",
        "M58.95,58.72C59.32,58.72 59.62,59.03 59.62,59.4C59.62,59.77 59.32,60.08 58.95,60.08C58.58,60.08 58.28,59.77 58.28,59.4C58.28,59.03 58.58,58.72 58.95,58.72Z",
    )
    val background = Path()

    companion object {
        // The part of the grid the cuttlefish fills.
        const val LEFT = 36f
        const val TOP = 34f
        const val WIDTH = 36f
        const val HEIGHT = 40f
    }
}

private val puffs = listOf(
    Triple(-9f, 2f, 7f), Triple(8f, 4f, 8f), Triple(0f, 9f, 10f), Triple(-14f, 11f, 5f), Triple(14f, 13f, 6f),
)

/** How far [t] is from [from] to [to], as 0 to 1. */
private fun part(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)
private fun smooth(v: Float) = v * v * (3 - 2 * v)
private fun speedUp(v: Float) = v * v * v
private fun slowDown(v: Float) = 1 - (1 - v) * (1 - v) * (1 - v)

private fun DrawScope.drawOpening(t: Float, fish: Cuttlefish, surface: Color, colour: Color) {
    val unit = fish.unit
    val middle = Offset(size.width / 2, size.height / 2)
    val inkAt = middle + Offset(0f, 16 * unit)
    val crouch = smooth(part(t, 0.12f, 0.38f)) * (1 - smooth(part(t, 0.38f, 0.5f)))
    val away = speedUp(part(t, 0.38f, 0.85f))
    val stretch = part(t, 0.4f, 0.6f)

    // The app's background, with a growing scalloped hole that shows Home.
    val open = speedUp(part(t, 0.5f, 1f))
    // Until it opens, a plain rectangle: a shape this big is slow to draw in the app's very first frame.
    if (open == 0f) drawRect(surface) else {
        fish.background.apply {
            rewind()
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            val radius = open * hypot(size.width, size.height) * 0.62f
            for (i in 0 until 96) {
                val a = (i / 96f * 2 * PI).toFloat()
                val r = radius * (1 + 0.07f * (1 - open) * cos(9 * a + open * 2))
                val x = inkAt.x + cos(a) * r
                val y = inkAt.y + sin(a) * r
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(fish.background, surface)
    }

    val ink = part(t, 0.38f, 0.8f)
    if (ink > 0f && ink < 1f) puffs.forEach { (x, y, r) ->
        val spread = slowDown(ink)
        drawCircle(
            colour.copy(alpha = 0.35f * (1 - ink)),
            radius = r * unit * (0.3f + 0.9f * spread),
            center = inkAt + Offset(x, y) * (unit * spread * 1.6f),
        )
    }

    if (away >= 1f) return
    val blink = 1 - 0.9f * sin(PI.toFloat() * part(t, 0.08f, 0.28f))
    val fold = part(t, 0.38f, 0.55f)
    val flap = sin(t * 5 * PI.toFloat()) * 7 * (1 - fold) - 22 * fold
    val corner = Offset(Cuttlefish.LEFT, Cuttlefish.TOP) * unit
    val tint = ColorFilter.tint(colour)
    withTransform({
        translate(middle.x, middle.y + unit * 4 * crouch - away * (size.height / 2 + unit * 30))
        scale(1 + 0.12f * crouch - 0.16f * stretch, 1 - 0.14f * crouch + 0.22f * stretch, Offset.Zero)
        translate(-54f * unit, -53.8f * unit)
    }) {
        rotate(-flap, Offset(63.4f, 48f) * unit) { drawImage(fish.rightFin, corner, colorFilter = tint) }
        rotate(flap, Offset(44.6f, 48f) * unit) { drawImage(fish.leftFin, corner, colorFilter = tint) }
        drawImage(fish.body, corner, colorFilter = tint)
        scale(1f, blink, Offset(54f, 60.3f) * unit) {
            drawImage(fish.eyes, corner, colorFilter = ColorFilter.tint(surface))
            drawImage(fish.pupils, corner, colorFilter = tint)
        }
    }
}
