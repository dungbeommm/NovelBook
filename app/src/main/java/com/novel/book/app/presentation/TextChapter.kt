package com.novel.book.app.presentation

/** All positions are UTF-16 offsets in the original chapter, including its line breaks. */
class TextChapter internal constructor(
    val text: String,
    private val starts: IntArray,
) {
    fun startOf(index: Int): Int = starts.getOrNull(index) ?: 0

    fun chunkAt(offset: Int): Int {
        val hit = starts.binarySearch(offset)
        return if (hit >= 0) hit else (-hit - 2).coerceAtLeast(0)
    }

    // PCM has no word timestamps. For a batched request resume at the estimated sentence start.
    fun spokenOffset(index: Int, elapsed: Long, duration: Long): Int {
        val first = startOf(index)
        if (duration <= 0 || elapsed <= 0) return first
        val end = starts.getOrNull(index + 1) ?: text.length
        val estimate = first + ((end - first) * (elapsed.toDouble() / duration).coerceIn(0.0, 1.0)).toInt()
        for (at in minOf(estimate, end - 1) downTo first + 1) {
            if (!text[at].isWhitespace() && text[at - 1].isWhitespace()) {
                var prev = at - 1
                while (prev > first && text[prev].isWhitespace() && text[prev] != '\n') prev--
                if (text[prev] in ".!?…。！？\n") return at
            }
        }
        return first
    }

    fun clamp(offset: Int): Int = offset.coerceIn(0, text.lastIndex.coerceAtLeast(0))

    fun fraction(offset: Int): Float = clamp(offset).toFloat() / text.lastIndex.coerceAtLeast(1)

    companion object {
        internal fun wordAt(text: String, offset: Int): Int {
            if (text.isEmpty()) return 0
            var cut = offset.coerceIn(0, text.lastIndex)
            while (cut < text.length && text[cut].isWhitespace()) cut++
            if (cut == text.length) {
                cut--
                while (cut > 0 && text[cut].isWhitespace()) cut--
            }
            if (cut > 0 && text[cut].isLowSurrogate()) cut--
            // A line of CJK prose may have no spaces between words.
            if (text[cut].code in 0x3040..0x9FFF) return cut
            while (cut > 0 && !text[cut - 1].isWhitespace() && text[cut - 1] !in "。！？") cut--
            return cut
        }

        /** Force a boundary at the visible word even for voices batching many sentences. */
        internal fun prepare(text: String, voice: String, resumeAt: Int = 0): Pair<TextChapter, List<String>> {
            val starts = ArrayList<Int>()
            val chunks = ArrayList<String>()
            fun append(part: String, base: Int) {
                chunks.addAll(splitIntoChunks(part, voiceId = voice, onStart = { starts.add(base + it) }))
            }
            val cut = if (resumeAt > 0) wordAt(text, resumeAt) else 0
            if (cut > 0) append(text.substring(0, cut), 0)
            append(text.substring(cut), cut)
            return TextChapter(text, starts.toIntArray()) to chunks
        }
    }
}
