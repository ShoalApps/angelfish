package io.github.shoalapps.swordfish.player

import org.schabi.newpipe.extractor.stream.Frameset
import org.schabi.newpipe.extractor.stream.StreamInfo

/** One small picture inside a sheet of them: where the sheet is, and which part of it to show. */
data class SeekFrame(val sheet: String, val left: Int, val top: Int, val width: Int, val height: Int)

/** Pictures of a video at regular moments, laid out in rows on a few larger images. */
data class SeekFrameSet(
    val sheets: List<String>,
    val width: Int,
    val height: Int,
    val count: Int,
    val everyMs: Int,
    val columns: Int,
    val rows: Int,
) {
    /** False for anything YouTube sends that couldn't be drawn. */
    val usable get() = sheets.isNotEmpty() && width > 0 && height > 0 && count > 0 && everyMs > 0 && columns > 0 && rows > 0

    /** The picture nearest before [ms]; times outside the video get the first or last one. */
    fun at(ms: Long): SeekFrame {
        val perSheet = columns * rows
        val last = minOf(count, sheets.size * perSheet) - 1
        val index = (ms / everyMs).coerceIn(0L, last.toLong()).toInt()
        val cell = index % perSheet
        return SeekFrame(sheets[index / perSheet], cell % columns * width, cell / columns * height, width, height)
    }
}

/**
 * What to show above your finger on the seek bar. [quick] is one small image covering most or all of
 * the video, so something shows at once; [sharp] takes over as its sheets arrive.
 */
data class SeekFrames(val quick: SeekFrameSet, val sharp: SeekFrameSet) {
    companion object {
        /** Wide enough to look clear in the bubble. On mobile data the middle size is used instead. */
        private const val METERED_WIDTH = 160

        fun of(info: StreamInfo, metered: Boolean): SeekFrames? = of(info.previewFrames.orEmpty().map { it.toSet() }, metered)

        fun of(sets: List<SeekFrameSet>, metered: Boolean): SeekFrames? {
            val usable = sets.filter { it.usable }.sortedBy { it.width * it.height }
            val quick = usable.firstOrNull() ?: return null
            // Measured on the longer side, so upright videos are treated like wide ones.
            val sharp = if (metered) usable.lastOrNull { maxOf(it.width, it.height) <= METERED_WIDTH } ?: quick else usable.last()
            return SeekFrames(quick, sharp)
        }

        private fun Frameset.toSet() =
            SeekFrameSet(urls.orEmpty(), frameWidth, frameHeight, totalCount, durationPerFrame, framesPerPageX, framesPerPageY)
    }
}
