package com.novel.book.app.video

import com.novel.book.app.model.ChapterFilter
import com.novel.book.app.model.ChapterListenStatus
import com.novel.book.app.model.ChapterUiModel

internal fun Film.episodeRows(source: String, history: List<Watch>, current: Int): List<ChapterUiModel> {
    val marks = history.asSequence().filter { it.source == source && it.title.id == title.id }
        .associateBy { it.episode }
    return episodes.mapIndexed { index, episode ->
        val mark = marks[episode.id]
        val status = when {
            mark == null || mark.position <= 0 -> ChapterListenStatus.UNPLAYED
            mark.duration > 0 && mark.position >= mark.duration -> ChapterListenStatus.COMPLETED
            else -> ChapterListenStatus.IN_PROGRESS
        }
        ChapterUiModel(
            index = index + 1, title = episode.name, url = "", chapterId = episode.id,
            status = status, isCurrent = index == current,
            progress = if (mark != null && mark.duration > 0) {
                (mark.position.toFloat() / mark.duration).coerceIn(0f, 1f)
            } else 0f,
        )
    }
}

internal fun filterEpisodes(rows: List<ChapterUiModel>, filter: ChapterFilter, query: String): List<ChapterUiModel> {
    val q = query.trim()
    return rows.filter { row ->
        val matches = when (filter) {
            ChapterFilter.ALL -> true
            ChapterFilter.LISTENING -> row.isCurrent || row.status == ChapterListenStatus.IN_PROGRESS
            ChapterFilter.HEARD -> row.status == ChapterListenStatus.COMPLETED
        }
        matches && (q.isEmpty() || row.title.contains(q, ignoreCase = true) ||
            "Tập ${row.index}".contains(q, ignoreCase = true))
    }
}
