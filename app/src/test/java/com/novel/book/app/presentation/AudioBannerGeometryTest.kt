package com.novel.book.app.presentation

import com.novel.book.app.presentation.screens.landscapeBannerSize
import org.junit.Assert.*
import org.junit.Test

class AudioBannerGeometryTest {
    @Test fun landscapeCardsUseOnlyAvailablePixels() {
        for (scale in listOf(.8f, 1f, 1.1f)) for (width in listOf(481, 601, 802, 1201)) {
            val gap = (10 * scale).toInt()
            val height = (278 * scale).toInt()
            for (rail in listOf(false, true)) for (count in 0..2) for (music in listOf(false, true)) {
                val card = landscapeBannerSize(width, height, gap, count, music, rail)
                val stacked = rail && count == 2
                val columns = if (stacked) 1 else count
                val used = columns * card.storyWidth + card.album + (columns + (if (music) 1 else 0) - 1).coerceAtLeast(0) * gap
                assertTrue(used <= width)
                assertEquals(music, card.album > 0)
                assertEquals(count > 0, card.storyHeight > 0)
                val storyHeight = if (stacked) 2 * card.storyHeight + gap else card.storyHeight
                assertTrue(maxOf(storyHeight, card.album) <= height)
                if (count > 0 && music) {
                    assertEquals(storyHeight, card.album)
                    assertEquals(card.album * 2, card.storyWidth)
                }
            }
        }
    }

    @Test fun smallCoverHasProportionalCorners() {
        assertEquals(24f, audioCoverRadius(240f, 320f, 24f), .01f)
        assertEquals(6.4f, audioCoverRadius(40f, 54f, 24f), .01f)
    }
}
