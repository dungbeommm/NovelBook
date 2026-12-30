package com.novel.book.app.presentation

import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.screens.recentMovies
import com.novel.book.app.presentation.screens.recentStories
import com.novel.book.app.video.Title
import com.novel.book.app.video.Watch
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeRecentTest {
    @Test fun eachFormatGetsItsOwnLimitAndListeningTimeCounts() {
        val books = (1..9).map { placeholderStory.copy(id = "$it", updatedAt = it.toLong(), isComic = false) }
        val comic = books.first().copy(id = "comic", isComic = true)
        val resumed = books.first().copy(lastListenedAt = 20L)
        val history = books + comic + resumed
        assertEquals(listOf(comic), recentStories(history, comics = true))
        assertEquals(listOf("1", "9", "8", "7", "6", "5"), recentStories(history, comics = false).map { it.id })
    }

    @Test fun newestEpisodeKeepsItsPosterAndDifferentSourcesStaySeparate() {
        val first = Watch("a", Title("film", "Film"), "1", "Ep 1", 20, 80, 1)
        val latest = first.copy(title = first.title.copy(coverUrl = "poster"), episode = "2", updated = 3)
        val other = first.copy(source = "b", updated = 2)
        assertEquals(listOf(latest, other), recentMovies(listOf(first, latest, other)))
    }
}
