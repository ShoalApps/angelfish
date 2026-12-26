package io.github.shoalapps.swordfish.ui.screens

import androidx.compose.runtime.MutableIntState

/** What you're looking for in Settings. [found] counts the rows that have it, and [group] is the heading they're under. */
data class SettingsSearch(val query: String, val found: MutableIntState, val group: String = "") {
    /** Every word has to be somewhere in the row or its heading, in English or in your language. */
    fun matches(row: List<String>, translate: (String) -> String): Boolean {
        val said = (row + group).flatMap { listOf(it, translate(it)) }
        return query.trim().split(Regex("\\s+")).all { word -> said.any { it.contains(word, ignoreCase = true) } }
    }
}
