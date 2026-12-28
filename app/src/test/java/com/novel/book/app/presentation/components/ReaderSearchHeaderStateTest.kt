package com.novel.book.app.presentation.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.runBlocking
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

    @Test fun openingAndFocusingPinsSameTitleThenRestoresPosition() = runBlocking {
        val native = FakeBehavior()
        val header = ReaderSearchHeaderState(native)
        header.open()
        assertTrue(header.isSearching)
        assertTrue(header.scrollBehavior.isPinned)
        assertEquals(0f, header.fraction, 0.0001f)
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = true)
        header.onFocusChange(true)
        header.finishFocusRequest()
        assertTrue(header.isSearching)
        assertEquals(Offset.Zero, header.scrollBehavior.nestedScrollConnection.onPostScroll(
            Offset.Zero, Offset(0f, 80f), NestedScrollSource.UserInput,
        ))
        assertEquals(-100f, native.state.heightOffset, 0.0001f)
        assertEquals(0f, header.fraction, 0.0001f)
        header.onFocusChange(false)
        assertFalse(header.isSearching)
        assertFalse(header.scrollBehavior.isPinned)
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = false)
        assertEquals(-50f, native.state.heightOffset, 0.0001f)
        assertEquals(0.5f, header.fraction, 0.0001f)
        assertNull(header.titleTargetOffset)
    }

    @Test fun tappingExpandedFieldAndOpeningCompactIconRestoreTheirOwnPositions() = runBlocking {
        for (original in listOf(0f, -23.5f, -100f)) {
            val native = FakeBehavior()
            native.state.heightOffset = original
            val header = ReaderSearchHeaderState(native)
            if (original == -100f) header.open() else header.onFocusChange(true)
            header.moveTitle(requireNotNull(header.titleTargetOffset), searching = true)
            assertEquals(-100f, native.state.heightOffset, 0.0001f)
            header.onFocusChange(true)
            header.finishFocusRequest()
            header.onFocusChange(false)
            if (original == 0f) assertEquals(0f, header.fraction, 0.0001f)
            header.moveTitle(requireNotNull(header.titleTargetOffset), searching = false)
            assertEquals(original, native.state.heightOffset, 0.0001f)
        }
    }

    @Test fun changedNativeTitleHeightRestoresOriginalFraction() = runBlocking {
        val native = FakeBehavior()
        val header = ReaderSearchHeaderState(native)
        header.onFocusChange(true)
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = true)
        native.state.heightOffsetLimit = -200f
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = true)
        assertEquals(-200f, native.state.heightOffset, 0.0001f)
        header.onFocusChange(false)
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = false)
        assertEquals(-100f, native.state.heightOffset, 0.0001f)
        assertEquals(0.5f, header.fraction, 0.0001f)
    }

    @Test fun rapidReopenKeepsOriginalSnapshotAndRejectsStaleReturn() = runBlocking {
        val native = FakeBehavior()
        val header = ReaderSearchHeaderState(native)
        header.onFocusChange(true)
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = true)
        header.onFocusChange(false)
        val oldTarget = requireNotNull(header.titleTargetOffset)
        header.open()
        header.moveTitle(oldTarget, searching = false)
        assertEquals(-100f, native.state.heightOffset, 0.0001f)
        header.onFocusChange(true)
        header.finishFocusRequest()
        header.onFocusChange(false)
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = false)
        assertEquals(-50f, native.state.heightOffset, 0.0001f)
    }

    @Test fun userVerticalScrollTakesOverFromReturnAndCancelsStaleWrites() = runBlocking {
        val native = FakeBehavior()
        val header = ReaderSearchHeaderState(native)
        header.onFocusChange(true)
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = true)
        header.onFocusChange(false)
        val staleTarget = requireNotNull(header.titleTargetOffset)
        header.scrollBehavior.nestedScrollConnection.onPostScroll(
            Offset.Zero, Offset(0f, 20f), NestedScrollSource.UserInput,
        )
        assertEquals(-80f, native.state.heightOffset, 0.0001f)
        assertNull(header.titleTargetOffset)
        header.moveTitle(staleTarget, searching = false)
        assertEquals(-80f, native.state.heightOffset, 0.0001f)
    }

    @Test fun failedFocusRequestAndDisposedHeaderRestoreWithoutLeavingPin() = runBlocking {
        val native = FakeBehavior()
        val header = ReaderSearchHeaderState(native)
        header.open()
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = true)
        header.finishFocusRequest()
        assertFalse(header.isSearching)
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = false)
        assertEquals(0.5f, header.fraction, 0.0001f)
        header.onFocusChange(true)
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = true)
        header.dispose()
        assertFalse(header.isSearching)
        assertEquals(-50f, native.state.heightOffset, 0.0001f)
        assertNull(header.titleTargetOffset)
    }

    @Test fun unmeasuredAndNonExpandableTitlesDoNotAnimateToSentinel() = runBlocking {
        val native = FakeBehavior()
        native.state.heightOffsetLimit = -Float.MAX_VALUE
        native.state.heightOffset = 0f
        val header = ReaderSearchHeaderState(native)
        header.open()
        assertNull(header.titleTargetOffset)
        native.state.heightOffsetLimit = 0f
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = true)
        assertEquals(0f, native.state.heightOffset, 0.0001f)
        header.finishFocusRequest()
        header.moveTitle(requireNotNull(header.titleTargetOffset), searching = false)
        assertEquals(0f, native.state.heightOffset, 0.0001f)
        assertNull(header.titleTargetOffset)
    }
}
