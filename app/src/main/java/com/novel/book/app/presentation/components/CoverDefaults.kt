package com.novel.book.app.presentation.components

import kotlin.math.absoluteValue

object CoverDefaults {
    // Tonal fallback palette used behind remote covers while loading or when a book has no cover.
    private val coverColors = arrayOf(
        "#B3AAA0", "#49261B", "#7E6047", "#1F1F1F",
        "#575757", "#796056", "#746C63", "#544644", "#788551", "#554644",
    )

    private fun index(key: String) =
        (key.ifBlank { "novelreader" }.hashCode().toLong().absoluteValue % coverColors.size).toInt()

    fun colorForKey(key: String): String = coverColors[index(key)]
}
