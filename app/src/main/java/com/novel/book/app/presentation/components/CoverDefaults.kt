package com.novel.book.app.presentation.components

import kotlin.math.absoluteValue

object CoverDefaults {
    // Average tones for gradient placeholders when a story has no cover image.
    private val coverColors = arrayOf(
        "#B3AAA0", "#49261B", "#7E6047", "#1F1F1F",
        "#575757", "#796056", "#746C63", "#544644", "#788551", "#554644",
    )

    private fun index(key: String) =
        (key.ifBlank { "novelreader" }.hashCode().toLong().absoluteValue % coverColors.size).toInt()

    fun colorForKey(key: String): String = coverColors[index(key)]
}
