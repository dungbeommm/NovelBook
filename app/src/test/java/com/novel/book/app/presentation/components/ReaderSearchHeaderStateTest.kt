package com.novel.book.app.presentation.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.*
import org.junit.Test
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBarState

class ReaderSearchHeaderStateTest {
    private class FakeBehavior : ScrollBehavior {
        override val state = TopAppBarState(-100f, -50f, 0f)
        override val isPinned = false
        override val snapAnimationSpec = null
        override val flingAnimationSpec = null
        override val nestedScrollConnection = object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val before = state.heightOffset
                state.heightOffset += available.y
                return Offset(0f, state.heightOffset - before)
            }
        }
    }

    @Test fun fractionFollowsNativeTitleAndRefreshGetsOnlyResidual() {
        val native = FakeBehavior()
        val header = ReaderSearchHeaderState(native)
        assertSame(native.state, header.scrollBehavior.state)
        assertEquals(0.5f, header.fraction, 0.0001f)
        val pull = Offset(0f, 80f)
        val consumed = header.scrollBehavior.nestedScrollConnection.onPostScroll(
            Offset.Zero, pull, NestedScrollSource.UserInput,
        )
        assertEquals(50f, consumed.y, 0.0001f)
        assertEquals(30f, (pull - consumed).y, 0.0001f)
        assertEquals(0f, header.fraction, 0.0001f)
    }

    @Test fun openingAndFocusingPinsSameTitleThenRestoresPosition() {
        val native = FakeBehavior()
        val header = ReaderSearchHeaderState(native)
        header.open()
        assertTrue(header.isSearching)
        assertTrue(header.scrollBehavior.isPinned)
        assertEquals(0f, header.fraction, 0.0001f)
        header.onFocusChange(true)
        header.finishFocusRequest()
        assertTrue(header.isSearching)
        assertEquals(Offset.Zero, header.scrollBehavior.nestedScrollConnection.onPostScroll(
            Offset.Zero, Offset(0f, 80f), NestedScrollSource.UserInput,
        ))
        assertEquals(-50f, native.state.heightOffset, 0.0001f)
        header.onFocusChange(false)
        assertFalse(header.isSearching)
        assertFalse(header.scrollBehavior.isPinned)
        assertEquals(0.5f, header.fraction, 0.0001f)
    }

    @Test fun failedFocusRequestDoesNotLeaveHeaderPinned() {
        val header = ReaderSearchHeaderState(FakeBehavior())
        header.open()
        header.finishFocusRequest()
        assertFalse(header.isSearching)
        assertEquals(0.5f, header.fraction, 0.0001f)
    }
}
