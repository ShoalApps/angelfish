package io.github.shoalapps.swordfish.player

import java.util.Locale

/** A readable piece of what is said in a video. */
data class TranscriptLine(val startMs: Long, val text: String)

object Transcript {
    /** Captions come a few words at a time; these limits join them into lines worth reading. */
    private const val LONG_ENOUGH = 70
    private const val TOO_LONG = 160
    private const val PAUSE_MS = 2_500L

    fun lines(cues: List<Cue>): List<TranscriptLine> {
        val out = mutableListOf<TranscriptLine>()
        var start = 0L
        var end = 0L
        val text = StringBuilder()
        fun finish() {
            if (text.isNotEmpty()) out += TranscriptLine(start, text.toString())
            text.clear()
        }
        for (cue in cues) {
            val words = cue.text.replace(Regex("\\s+"), " ").trim()
            if (words.isEmpty()) continue
            val sentenceOver = text.isNotEmpty() && text.last() in ".?!。？！"
            if (text.isNotEmpty() && (cue.startMs - end > PAUSE_MS || text.length + words.length > TOO_LONG || text.length >= LONG_ENOUGH || (sentenceOver && text.length >= LONG_ENOUGH / 2))) finish()
            if (text.isEmpty()) start = cue.startMs else text.append(' ')
            text.append(words)
            end = maxOf(end, cue.endMs)
        }
        finish()
        return out
    }

    /** The line being said at [ms], or -1 before the first. */
    fun indexAt(lines: List<TranscriptLine>, ms: Long): Int = lines.indexOfLast { it.startMs <= ms }

    /** Lines with every word of [query], in any order. */
    fun search(lines: List<TranscriptLine>, query: String): List<TranscriptLine> {
        val words = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return if (words.isEmpty()) lines else lines.filter { line -> words.all { line.text.contains(it, ignoreCase = true) } }
    }

    /** Your language if there is one. [tracks] already has captions someone wrote before automatic ones. */
    fun preferred(tracks: List<CaptionTrack>, language: String = Locale.getDefault().displayLanguage): CaptionTrack? =
        tracks.firstOrNull { it.label.startsWith(language, ignoreCase = true) } ?: tracks.firstOrNull()
}
