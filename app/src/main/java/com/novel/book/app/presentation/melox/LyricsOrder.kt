// From Melox AppSettings.kt @ d19d5a1 (GPL-3.0). See third_party/melox.
package com.novel.book.app.presentation.melox

enum class LyricsPriority { EMBEDDED, LRC, TTML, OTHER }

data class LyricsOrder(
    val items: List<LyricsPriority> = LyricsPriority.entries,
    val otherFirst: LyricsFormat = LyricsFormat.YRC,
) {
    val otherFormats = LyricsFormat.entries.filterNot { it == LyricsFormat.LRC || it == LyricsFormat.TTML }
        .sortedBy { it != otherFirst }

    private fun formatsFor(item: LyricsPriority): List<LyricsFormat> = when (item) {
        LyricsPriority.EMBEDDED -> emptyList()
        LyricsPriority.LRC -> listOf(LyricsFormat.LRC)
        LyricsPriority.TTML -> listOf(LyricsFormat.TTML)
        LyricsPriority.OTHER -> otherFormats
    }

    val formats = items.flatMap(::formatsFor)
    val embeddedIndex = items.takeWhile { it != LyricsPriority.EMBEDDED }.sumOf { formatsFor(it).size }

    fun move(from: Int, to: Int): LyricsOrder {
        if (from !in items.indices || to !in items.indices || from == to) return this
        return copy(items = items.toMutableList().apply { add(to, removeAt(from)) })
    }

    companion object {
        fun restore(saved: String?, source: String? = null, format: String? = null): LyricsOrder {
            val other = LyricsFormat.entries.firstOrNull {
                it.name == format && it != LyricsFormat.LRC && it != LyricsFormat.TTML
            }
            val stored = saved.orEmpty().split(',').mapNotNull { name ->
                LyricsPriority.entries.firstOrNull { it.name == name }
            }
            val order = if (stored.isNotEmpty()) (stored + LyricsPriority.entries).distinct() else {
                val first = when {
                    other != null -> LyricsPriority.OTHER
                    format == "TTML" -> LyricsPriority.TTML
                    else -> LyricsPriority.LRC
                }
                val files = LyricsPriority.entries.filterNot { it == LyricsPriority.EMBEDDED }.sortedBy { it != first }
                if (source == "SIDECAR") files + LyricsPriority.EMBEDDED else listOf(LyricsPriority.EMBEDDED) + files
            }
            return LyricsOrder(order, other ?: LyricsFormat.YRC)
        }
    }
}

enum class JapaneseReadingStyle {
    ROMAJI,
    KANJI_ROMAJI,
    FURIGANA,
}
