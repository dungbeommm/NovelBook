package com.novel.book.app.video

import com.novel.book.app.model.Tab
import org.junit.Assert.*
import org.junit.Test

class VideoPresentationPolicyTest {
    @Test fun mediaLevelsUseTheDeviceRangeAndRoundToTheNearestStep() {
        val level = MediaLevel(minimum = 2, maximum = 17, index = 7)
        assertEquals(1f / 3f, level.fraction, 0.001f)
        assertEquals(7, level.indexFor(level.fraction))
        assertEquals(10, level.indexFor(.5f))
        assertEquals(2, level.indexFor(-1f))
        assertEquals(17, level.indexFor(2f))
        assertEquals(7, level.indexFor(Float.NaN))
        assertTrue(level.copy(index = 2).silent)
        assertEquals(0f, level.copy(muted = true).fraction, 0f)
    }

    @Test fun unavailableAndFixedRoutesIgnoreWrites() {
        assertFalse(MediaLevel().adjustable)
        assertEquals(0f, MediaLevel().fraction, 0f)
        val fixed = MediaLevel(maximum = 15, index = 9, fixed = true)
        assertFalse(fixed.adjustable)
        assertEquals(9, fixed.indexFor(.2f))
        assertEquals(.6f, fixed.fraction, 0.001f)
    }

    @Test fun gesturesDefaultToEnabledAndCanBeDisabledIndependently() {
        val options = VideoGestureOptions()
        assertTrue(options.brightness && options.volume && options.holdSpeed)
        val noVolume = options.copy(volume = false)
        assertTrue(noVolume.brightness && !noVolume.volume && noVolume.holdSpeed)
    }

    @Test fun jumpsClampAtEdgesAndRejectUnknownDuration() {
        assertEquals(0L, videoJumpTarget(900L, 80_000L, false))
        assertEquals(35_000L, videoJumpTarget(25_000L, 80_000L, true))
        assertEquals(15_000L, videoJumpTarget(25_000L, 80_000L, false))
        assertEquals(80_000L, videoJumpTarget(78_000L, 80_000L, true))
        assertNull(videoJumpTarget(3000L, -1L, true))
        assertNull(videoJumpTarget(3000L, 0L, false))
    }

    @Test fun verticalAdjustmentsRespectDirectionAndLimits() {
        assertEquals(0.75f, videoDragLevel(0.5f, -75f, 400), 0.001f)
        assertEquals(0.25f, videoDragLevel(0.5f, 75f, 400), 0.001f)
        assertEquals(0f, videoDragLevel(0.1f, 800f, 400), 0.001f)
        assertEquals(1f, videoDragLevel(0.7f, -800f, 400), 0.001f)
    }

    @Test fun hiddenMiniOnlyReappearsOnFilmTabEntry() {
        assertTrue(revealVideoMiniOnTabEntry(Tab.HOME, Tab.VIDEO))
        assertTrue(revealVideoMiniOnTabEntry(Tab.SETTINGS, Tab.VIDEO))
        assertFalse(revealVideoMiniOnTabEntry(Tab.VIDEO, Tab.VIDEO))
        assertFalse(revealVideoMiniOnTabEntry(Tab.VIDEO, Tab.HOME))
    }

    @Test fun normalPlayerFitsLandscapeAndPortraitWithoutStretching() {
        assertEquals(300f, fittedVideoSize(300f, 600f, 16f / 9f).first, 0.01f)
        assertEquals(168.75f, fittedVideoSize(300f, 600f, 16f / 9f).second, 0.01f)
        assertEquals(168.75f, fittedVideoSize(600f, 300f, 9f / 16f).first, 0.01f)
        assertEquals(300f, fittedVideoSize(600f, 300f, 9f / 16f).second, 0.01f)
        assertEquals(16f / 9f, validVideoAspect(Float.NaN), 0.001f)
    }

    @Test fun filmMiniOnlyOpensAndExpandedOnlyMinimizesWithAudioThresholds() {
        fun mini(distance: Float, velocity: Float = 0f) =
            videoMiniSwipe(distance, velocity, 32f, 10f, 600f, expanded = false)
        fun stage(distance: Float, velocity: Float = 0f) =
            videoMiniSwipe(distance, velocity, 42f, 12f, 600f, expanded = true)
        assertEquals(VideoMiniSwipe.OPEN, mini(-32f))
        assertEquals(VideoMiniSwipe.OPEN, mini(-10f, -600f))
        assertEquals(VideoMiniSwipe.NONE, mini(100f, 900f))
        assertEquals(VideoMiniSwipe.NONE, mini(-9f, -900f))
        assertEquals(VideoMiniSwipe.MINIMIZE, stage(42f))
        assertEquals(VideoMiniSwipe.MINIMIZE, stage(12f, 600f))
        assertEquals(VideoMiniSwipe.NONE, stage(-100f, -900f))
        assertEquals(VideoMiniSwipe.NONE, stage(11f, 900f))
    }

    @Test fun revealFollowsFingerAndReversesForMinimize() {
        assertEquals(0f, videoRevealFraction(0f, 800f), 0f)
        assertEquals(0.25f, videoRevealFraction(200f, 800f), 0.001f)
        assertEquals(0.75f, videoExpandedRevealFraction(0.25f, true), 0.001f)
        assertEquals(0.25f, videoExpandedRevealFraction(0.25f, false), 0.001f)
        assertEquals(1f, videoRevealFraction(900f, 800f), 0f)
        assertEquals(0f, videoRevealFraction(-20f, 800f), 0f)
    }

    @Test fun releaseVelocityUsesMeasuredTravelAndIsBounded() {
        assertEquals(1f, videoRevealVelocity(800f, 800f), 0f)
        assertEquals(-1f, videoRevealVelocity(-800f, 800f), 0f)
        assertEquals(8f, videoRevealVelocity(9000f, 100f), 0f)
        assertEquals(-8f, videoRevealVelocity(-9000f, 100f), 0f)
    }

    @Test fun filmHeaderRetainsRealEpisodeOrUsesNumberForDuplicateLabel() {
        assertEquals("Tập đặc biệt", videoHeaderEpisodeLabel("Tên phim", "Tập đặc biệt", 1))
        assertEquals("Tập 3", videoHeaderEpisodeLabel("Tên phim", "Tên phim", 2))
        assertEquals("Tập 1", videoHeaderEpisodeLabel("Tên phim", "", 0))
    }

    @Test fun childFilmRouteRestoresSourceShelfQueryAndTitlesEvenAcrossSources() {
        val originalTitles = listOf(Title("original", "Kết quả đang xem"))
        val route = VideoDetailRoute("source-b", "film-b", "source-a",
            VideoShelf.SAVED, "query", originalTitles)
        val detail = VideoState(source = "source-b", shelf = VideoShelf.SAVED,
            film = Film(Title("film-b", "Phim khác nguồn"), listOf(Episode("e1", "Tập 1"))),
            waiting = true, error = "lỗi giả lập", detailRoute = route)
        val restored = detail.browserPage()
        assertEquals("source-a", restored.source)
        assertEquals(VideoShelf.SAVED, restored.shelf)
        assertEquals("query", restored.query)
        assertEquals(originalTitles, restored.titles)
        assertNull(restored.film)
        assertNull(restored.detailRoute)
        assertNull(restored.error)
        assertFalse(restored.waiting)
    }
}
