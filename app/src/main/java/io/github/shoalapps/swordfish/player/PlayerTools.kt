package io.github.shoalapps.swordfish.player

import java.util.Locale
import kotlin.math.roundToInt

/** The playback speed slider's range; it moves in steps of 0.05. */
const val MIN_SPEED = 0.25f
const val MAX_SPEED = 3f

/** The nearest step of 0.05 within range. Counted in whole steps, so there's no float drift. */
fun snapSpeed(speed: Float): Float = (speed.coerceIn(MIN_SPEED, MAX_SPEED) * 20f).roundToInt() / 20f

/** "1.15x", "1.5x", "2x". */
fun formatSpeed(speed: Float): String =
    String.format(Locale.UK, "%.2f", speed).trimEnd('0').trimEnd('.') + "x"

/** Adds the time to a link that doesn't already have it (share links left unsanitised don't). */
fun withTimestamp(link: String, atSeconds: Long): String {
    if (atSeconds <= 0) return link
    val base = link.substringBefore('#')
    val fragment = link.removePrefix(base)
    val path = base.substringBefore('?')
    val query = base.substringAfter('?', "").split('&').filter { it.isNotEmpty() && !it.startsWith("t=") }
    return path + "?" + (query + "t=$atSeconds").joinToString("&") + fragment
}

/** When the sleep timer goes off after adding [minutes] more. */
fun extendSleep(sleepAtMs: Long, nowMs: Long, minutes: Int = 10): Long = maxOf(sleepAtMs, nowMs) + minutes * 60_000L

/** Seconds left on the sleep timer, rounded up so it only reads 0:00 once it's done. */
fun secondsLeft(sleepAtMs: Long, nowMs: Long): Long = (sleepAtMs - nowMs + 999).coerceAtLeast(0) / 1000

/**
 * Repeating a section (A–B repeat): on reaching [endMs], playback goes back to [startMs].
 * Seeking past the end yourself lets you carry on; going back before it starts repeating again.
 */
data class SectionRepeat(val startMs: Long? = null, val endMs: Long? = null, val released: Boolean = false) {
    private val armed get() = startMs != null && endMs != null && !released

    /** A new start; an end that's now before it (or too close) is dropped. */
    fun withStart(ms: Long) = SectionRepeat(ms, endMs?.takeIf { it - ms >= MIN_LENGTH_MS })

    /** A new end, or null if there's no start yet or it isn't far enough after it. */
    fun withEnd(ms: Long): SectionRepeat? =
        if (startMs == null || ms - startMs < MIN_LENGTH_MS) null else SectionRepeat(startMs, ms)

    /** You sought to [ms]. */
    fun seekedTo(ms: Long) = copy(released = endMs != null && ms >= endMs)

    /** Playback is at [positionMs]. */
    fun at(positionMs: Long) = if (released && endMs != null && positionMs < endMs) copy(released = false) else this

    /** Where to go back to, if playing (or skipping) to [positionMs] reaches the end of the section. */
    fun loopFrom(positionMs: Long): Long? = if (armed && positionMs >= endMs!!) startMs else null

    /** Where to go back to when the video itself ends while repeating. */
    fun loopAtVideoEnd(): Long? = if (armed) startMs else null

    companion object {
        const val MIN_LENGTH_MS = 1000L
    }
}
