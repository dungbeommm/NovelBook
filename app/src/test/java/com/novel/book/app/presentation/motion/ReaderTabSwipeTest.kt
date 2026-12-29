package com.novel.book.app.presentation.motion

import org.junit.Assert.*
import org.junit.Test

class ReaderTabSwipeTest {
    @Test fun firstTabBackDirectionHasNoTargetAndRemainsAvailableForBack() {
        assertNull(adjacentReaderTab(0, 4, towardPrevious = true))
        assertEquals(1, adjacentReaderTab(0, 4, towardPrevious = false))
    }

    @Test fun laterTabOnlyMovesOnePageEvenWhenDestinationIsFirst() {
        assertEquals(0, adjacentReaderTab(1, 4, towardPrevious = true))
        assertEquals(1, adjacentReaderTab(2, 4, towardPrevious = true))
        assertEquals(3, adjacentReaderTab(2, 4, towardPrevious = false))
    }

    @Test fun boundaryAndInvalidSelectionsNeverClaimAGesture() {
        assertNull(adjacentReaderTab(3, 4, towardPrevious = false))
        assertNull(adjacentReaderTab(0, 1, towardPrevious = true))
        assertNull(adjacentReaderTab(0, 1, towardPrevious = false))
        assertNull(adjacentReaderTab(-1, 4, towardPrevious = false))
        assertNull(adjacentReaderTab(0, 0, towardPrevious = true))
    }
}
