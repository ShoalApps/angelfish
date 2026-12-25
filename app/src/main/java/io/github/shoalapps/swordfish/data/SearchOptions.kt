package io.github.shoalapps.swordfish.data

import java.io.ByteArrayOutputStream
import java.util.Base64

/** Narrows a search to some videos, with the same choices YouTube's own search offers. */
data class SearchOptions(
    val date: UploadDate = UploadDate.ANY,
    val length: Length = Length.ANY,
    val order: Order = Order.RELEVANCE,
) {
    // The numbers are the ones YouTube's search understands.
    enum class UploadDate(val label: String, val code: Int) {
        ANY("Any time", 0), TODAY("Today", 2), WEEK("This week", 3), MONTH("This month", 4), YEAR("This year", 5)
    }
    enum class Length(val label: String, val code: Int) {
        ANY("Any length", 0), SHORT("Under 3 minutes", 4), MEDIUM("3 to 20 minutes", 5), LONG("Over 20 minutes", 2)
    }
    enum class Order(val label: String, val code: Int) {
        RELEVANCE("Best match", 0), POPULARITY("Most popular", 3)
    }

    val active get() = this != SearchOptions()

    /** The search's "params" value: a small protocol buffer, asking for videos that match. */
    fun params(): String {
        val filters = ByteArrayOutputStream().apply {
            number(1, date.code)
            number(2, VIDEOS)
            number(3, length.code)
        }.toByteArray()
        val bytes = ByteArrayOutputStream().apply {
            number(1, order.code)
            write(2 shl 3 or 2)
            write(filters.size)
            write(filters)
            // Search for what was typed, as every other search here does.
            write(byteArrayOf(0xF0.toByte(), 0x01, 0x01))
        }.toByteArray()
        return Base64.getUrlEncoder().encodeToString(bytes).replace("=", "%3D")
    }

    private fun ByteArrayOutputStream.number(field: Int, value: Int) {
        if (value == 0) return
        write(field shl 3)
        write(value)
    }

    private companion object { const val VIDEOS = 1 }
}
