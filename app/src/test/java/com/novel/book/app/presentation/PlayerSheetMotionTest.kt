package com.novel.book.app.presentation

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import com.novel.book.app.presentation.components.miniDragAxis
import com.novel.book.app.presentation.melox.sharedContainerRect
import org.junit.Assert.*
import org.junit.Test

class PlayerSheetMotionTest {
    @Test fun recordingGenerationRejectsStaleOrPartialFrames() {
        val portrait = IntSize(400, 800)
        val landscape = IntSize(800, 400)
        val old = RecordingGeneration(portrait)
        val fresh = RecordingGeneration(landscape)
        for (part in SheetPart.entries) old.mark(part, portrait)
        assertTrue(old.ready(true))
        fresh.mark(SheetPart.CONTENT, portrait)
        fresh.mark(SheetPart.BACKGROUND, landscape)
        assertFalse(fresh.ready(false))
        fresh.mark(SheetPart.CONTENT, landscape)
        assertTrue(fresh.ready(false))
        fresh.mark(SheetPart.ART, IntSize.Zero)
        assertFalse(fresh.ready(true))
        fresh.mark(SheetPart.ART, IntSize(120, 190))
        assertTrue(fresh.ready(true))
    }

    @Test fun dragKeepsItsInputOwnerUntilRelease() {
        assertEquals(PlayerInputOwner.MINI, playerSheetInputOwner(true, true, true, .82f, true))
        assertEquals(PlayerInputOwner.FULL, playerSheetInputOwner(false, true, false, .1f, true))
        assertEquals(PlayerInputOwner.MINI, playerSheetInputOwner(false, false, false, .2f, true))
        assertEquals(PlayerInputOwner.FULL, playerSheetInputOwner(false, false, false, .21f, true))
        assertEquals(PlayerInputOwner.NONE, playerSheetInputOwner(true, false, false, .1f, false))
        assertEquals(PlayerInputOwner.FULL, playerSheetInputOwner(true, false, false, 1f, false))
    }

    @Test fun draggingDoesNotWaitForDestinationPixels() {
        val transition = PlayerSheetTransitionState()
        var finger = 0f
        transition.progress = { finger }
        for (p in listOf(0f, .05f, .1f, .4f, .07f, .9f, 1f, .95f, .45f, 0f)) {
            finger = p
            for (full in listOf(true, false)) {
                transition.atFull = full
                transition.ready = false
                assertEquals(p, transition.displayed(), .0001f)
                transition.ready = true
                assertEquals(p, transition.displayed(), .0001f)
            }
        }
    }

    @Test fun neighbouringIslandPreservesTheMeasuredGap() {
        val host = Rect(5f, 18f, 405f, 820f)
        val left = Rect(17f, 680f, 330f, 732f)
        val right = Rect(338f, 680f, 390f, 732f)
        for (p in listOf(0f, .05f, .1f, .9f, .45f, .3f, .02f, 0f)) {
            val rightStart = right.left + islandOffset(left, host, p, true)
            val leftEnd = left.right + islandOffset(right, host, p, false)
            assertEquals(8f, rightStart - sharedContainerRect(left, host, p).right, .001f)
            assertEquals(8f, sharedContainerRect(right, host, p).left - leftEnd, .001f)
        }
    }

    @Test fun contentHandoff() {
        assertEquals(1f, playerSheetMiniContentAlpha(0f), .001f)
        assertEquals(0f, playerSheetBarAlpha(.2f), .001f)
        assertTrue(playerSheetMiniContentAlpha(.2f) > 0f)
        assertEquals(.125f, playerSheetMiniContentAlpha(.15f), .001f)
        assertEquals(0f, playerSheetMiniContentAlpha(.3f), .001f)
        assertEquals(0f, playerSheetContentAlpha(.1f), .001f)
        assertEquals(.125f, playerSheetContentAlpha(.35f), .001f)
        assertEquals(1f, playerSheetContentAlpha(.6f), .001f)
    }

    @Test fun controlsAndNavigationKeepTheirInsets() {
        val host = Rect(0f, 0f, 400f, 800f)
        for (dock in listOf(Rect(12f, 680f, 388f, 732f), Rect(336f, 680f, 388f, 732f))) {
            val buttons = Rect(dock.right - 50f, dock.top, dock.right - 4f, dock.bottom)
            for (p in listOf(0f, .6f, .25f, .95f, 1f, .1f, 0f)) {
                val frame = sharedContainerRect(dock, host, p)
                assertEquals(frame.bottom, dock.bottom + playerNavigationOffset(dock, host, p), .001f)
                assertEquals(frame.right - 4f, buttons.right +
                    sharedMiniPlayerControlsTranslationX(dock, frame, buttons), .001f)
            }
        }
    }

    @Test fun artworkUsesRealEndpointsAndLandscapeEdges() {
        val source = Rect(0f, 600f, 40f, 640f)
        val target = Rect(100f, 40f, 300f, 340f)
        assertEquals(source, sheetArtworkFrame(source, target, 0f, false))
        assertEquals(target, sheetArtworkFrame(source, target, 1f, false))
        val mid = sheetArtworkFrame(source, target, .5f, false)
        assertEquals(177.5f, mid.center.x, .001f)
        assertEquals(501.75f, mid.center.y, .001f)
        assertEquals(sharedContainerRect(source, target, .5f), sheetArtworkFrame(source, target, .5f, true))
    }

    @Test fun diagonalWaitsForIntent() {
        assertNull(miniDragAxis(7f, 0f, 8f))
        assertNull(miniDragAxis(-40f, 41f, 8f))
        assertEquals(Orientation.Horizontal, miniDragAxis(-80f, 41f, 8f))
        assertEquals(Orientation.Vertical, miniDragAxis(40f, -80f, 8f))
    }

    @Test fun dragCanReverseDuringSettle() {
        assertTrue(playerSheetDragTarget(0f, .6f, 800f, true, 1f, .65f))
        assertFalse(playerSheetDragTarget(0f, .5f, 800f, true, 1f, .65f))
        assertTrue(playerSheetDragTarget(-150f, .2f, 800f, true, 1f, .65f))
        assertFalse(playerSheetDragTarget(150f, .8f, 800f, false, 1f, .2f))
    }
}
