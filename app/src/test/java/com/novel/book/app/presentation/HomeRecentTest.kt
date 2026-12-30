package com.novel.book.app.presentation

import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.screens.bannerAlbumSide
import com.novel.book.app.presentation.screens.recommendationSize
import com.novel.book.app.model.placeholderStory
import com.novel.book.app.presentation.screens.bannerStories
import com.novel.book.app.presentation.screens.bannerProgress
import com.novel.book.app.presentation.screens.recentMovies
import com.novel.book.app.presentation.screens.recentStories
import com.novel.book.app.video.Title
import com.novel.book.app.video.Watch
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeRecentTest {
    @Test fun bentoAlbumFitsNarrowCardsAndRecommendationsScaleOnBothAxes() {
        assertEquals(38.dp, bannerAlbumSide(50.dp))
        assertEquals(44.dp, bannerAlbumSide(56.dp))
        assertEquals(46.dp, bannerAlbumSide(120.dp))
        for (width in listOf(92f, 116f, 146f)) {
            val size = recommendationSize(width.dp)
            assertEquals(width * .9f, size.width.value, .01f)
            assertEquals((width / .75f + 42f) * .9f, size.height.value, .01f)
        }
    }

    @Test fun chapterAndPercentageRemainVisibleAtDifferentWidths() {
        assertEquals("Chương 1234 · 100%", bannerProgress(1234, 100) { true })
        assertEquals("Ch. 1234 · 100%", bannerProgress(1234, 100) { it.startsWith("Ch.") })
        assertEquals("Ch. 1234\n100%", bannerProgress(1234, 100) { false })
    }

    @Test fun bannerUsesTheMostRecentReadOrListenAndNeverInventsMissingCards() {
        val novel = placeholderStory.copy(id = "text", isComic = false, updatedAt = 1, lastListenedAt = 2)
        val comic = novel.copy(id = "comic", isComic = true, updatedAt = 3, lastListenedAt = 0)
        assertEquals(emptyList<String>(), bannerStories(null, null))
        assertEquals(listOf(novel), bannerStories(novel, null))
        assertEquals(listOf(comic), bannerStories(null, comic))
        assertEquals(listOf(comic, novel), bannerStories(novel, comic))
        val listened = novel.copy(lastListenedAt = 4)
        assertEquals(listOf(listened, comic), bannerStories(listened, comic))
    }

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
