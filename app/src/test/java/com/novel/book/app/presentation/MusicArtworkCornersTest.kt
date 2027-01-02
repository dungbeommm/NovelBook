package com.novel.book.app.presentation

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class MusicArtworkCornersTest {
    @Test fun albumCoverFollowsMaterialRadiusMinusSixDpInset() {
        assertEquals(0.dp, musicInsetArtworkCorner(16.dp, 0, 6.dp, 54.dp))
        assertEquals(2.dp, musicInsetArtworkCorner(16.dp, 50, 6.dp, 54.dp))
        assertEquals(10.dp, musicInsetArtworkCorner(16.dp, 100, 6.dp, 54.dp))
        assertEquals(18.dp, musicInsetArtworkCorner(16.dp, 150, 6.dp, 54.dp))
        assertEquals(26.dp, musicInsetArtworkCorner(16.dp, 200, 6.dp, 54.dp))
    }

    @Test fun activeSongCoverUsesEightDpInsetAndClampsToHalfCoverSize() {
        assertEquals(0.dp, musicInsetArtworkCorner(16.dp, 0, 8.dp, 44.dp))
        assertEquals(0.dp, musicInsetArtworkCorner(16.dp, 50, 8.dp, 44.dp))
        assertEquals(8.dp, musicInsetArtworkCorner(16.dp, 100, 8.dp, 44.dp))
        assertEquals(16.dp, musicInsetArtworkCorner(16.dp, 150, 8.dp, 44.dp))
        assertEquals(22.dp, musicInsetArtworkCorner(16.dp, 200, 8.dp, 44.dp))
    }
}
