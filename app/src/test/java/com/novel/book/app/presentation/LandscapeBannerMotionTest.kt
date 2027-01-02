package com.novel.book.app.presentation

import com.novel.book.app.presentation.screens.landscapePlacement
import org.junit.Assert.*
import org.junit.Test

class LandscapeBannerMotionTest {
    @Test fun animatedCardsStayInsideAvailableWidthAndDoNotOverlap() {
        for (width in listOf(361, 528, 699, 960, 1344)) for (step in 0..100) {
            val frame = landscapePlacement(width, 180, 288, 10, 2, true, step / 100f)
            val card = frame.size
            assertTrue(frame.width <= width)
            assertEquals(frame.height, card.album)
            assertEquals(frame.height, card.storyHeight + frame.secondY)
            assertTrue(frame.secondX >= card.storyWidth + 10 || frame.secondY >= card.storyHeight + 10)
            assertEquals(frame.albumX, frame.secondX + card.storyWidth + 10)
            if (step == 0 || step == 100) assertEquals(2 * card.album, card.storyWidth)
        }
    }

    @Test fun missingCardsReserveNoSpace() {
        for (n in 0..2) for (music in listOf(true, false)) for (t in listOf(0f, .5f, 1f)) {
            val frame = landscapePlacement(688, 192, 270, 10, n, music, t)
            if (!music) assertEquals(0, frame.size.album)
            if (n == 0) assertEquals(frame.size.album, frame.width)
            if (n == 1 && !music) assertEquals(frame.size.storyWidth, frame.width)
        }
    }
}
