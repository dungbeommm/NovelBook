package com.novel.book.app.engine.sources

/**
 * Search hit returned by an installed NovelBook extension or aggregated search stream.
 */
data class SearchHit(
    val title: String,
    val url: String,
    val author: String = "",
    val coverUrl: String = "",
    val source: String = "",
    val score: Double = 0.0,
    val exact: Boolean = false,
    val mirrors: List<String> = emptyList(),
    val extensionId: String? = null,
)
