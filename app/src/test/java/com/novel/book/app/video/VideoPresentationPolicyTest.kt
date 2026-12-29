package com.novel.book.app.video

import com.novel.book.app.presentation.MiniSession
import com.novel.book.app.presentation.MiniKind
import com.novel.book.app.presentation.canRestoreFilm
import org.junit.Assert.*
import org.junit.Test

class VideoPresentationPolicyTest {
    @Test fun tapZonesKeepTheMiddleFortyPercentForPlayPause() {
        assertEquals(MovieTapZone.LEFT, movieTapZone(29f, 100))
        assertEquals(MovieTapZone.CENTER, movieTapZone(30f, 100))
        assertEquals(MovieTapZone.CENTER, movieTapZone(69f, 100))
        assertEquals(MovieTapZone.RIGHT, movieTapZone(70f, 100))
        assertEquals(MovieTapZone.CENTER, movieTapZone(0f, 0))
    }

    @Test fun jumpsAccumulateOnOneSideUntilDirectionOrTimeChanges() {
        var jump = nextMovieJump(null, true, 100L)
        assertEquals(15, jump.steps * VIDEO_JUMP_SECONDS)
        for (n in 2..4) {
            jump = nextMovieJump(jump, true, n * 100L)
            assertEquals(15 * n, jump.steps * VIDEO_JUMP_SECONDS)
        }
        assertEquals(1, nextMovieJump(jump, false, 450L).steps)
        assertEquals(1, nextMovieJump(jump, true, 400L + MOVIE_JUMP_WINDOW_MS + 1).steps)
    }

    @Test fun liftingChangesSensitivityWithoutJumpingToTheFinger() {
        var fraction = .5f
        for ((lift, divisor) in listOf(-48f to 1, 47f to 1, 48f to 2, 96f to 4, 144f to 8, 400f to 8, 0f to 1)) {
            assertEquals(divisor, scrubDivisor(lift))
            assertEquals(fraction, scrubFraction(fraction, 0f, 400f, divisor), 0f)
            val next = scrubFraction(fraction, 40f, 400f, divisor)
            assertEquals(.1f / divisor, next - fraction, .00001f)
            fraction = next
        }
    }

    @Test fun fineScrubClampsAndKeepsAnHourBoundaryStable() {
        assertEquals(0f, scrubFraction(.01f, -500f, 400f, 8), 0f)
        assertEquals(1f, scrubFraction(.99f, 500f, 400f, 8), 0f)
        assertEquals(3_600_000L, scrubPosition(7_200_000L, .5f))
        assertEquals(7_200_000L, scrubPosition(7_200_000L, 1.1f))
        assertEquals(0L, scrubPosition(-1L, .5f))
        assertEquals(0L, scrubPosition(7_200_000L, -.1f))
        val finer = scrubFraction(.5f, -50f, 400f, 8)
        assertEquals(.484375f, finer, 0f)
        assertEquals(finer, scrubFraction(finer, 0f, 400f, 1), 0f)
    }

    @Test fun volumeIconsFollowMuteAndDeviceRange() {
        val level = MediaLevel(minimum = 2, maximum = 12, index = 7)
        assertEquals(MovieSpeaker.HIGH, level.speaker())
        assertEquals(MovieSpeaker.LOW, level.copy(index = 6).speaker())
        assertEquals(MovieSpeaker.MUTED, level.copy(index = 2).speaker())
        assertEquals(MovieSpeaker.MUTED, level.copy(muted = true).speaker())
    }

    @Test fun landscapeIsIndependentOfFullscreenAndPip() {
        val options = VideoGestureOptions()
        assertFalse(options.autoLandscape)
        val horizontal = options.copy(autoLandscape = true)
        assertTrue(horizontal.autoLandscape)
        assertFalse(horizontal.autoPip || horizontal.alwaysFullscreen)
    }

    @Test fun liveGlassTradesPixelsForFreshnessWithinTheOriginalBudget() {
        val live = videoGlassSampling(continuous = true, sheet = false)
        val sheet = videoGlassSampling(continuous = true, sheet = true)
        val still = videoGlassSampling(continuous = false, sheet = false)
        assertTrue(live.intervalMs in 1L..100L)
        assertTrue(sheet.intervalMs > live.intervalMs)
        assertEquals(384, still.maxEdge)
        for (sample in listOf(live, sheet)) {
            assertTrue(sample.maxEdge > 0)
            assertTrue(sample.maxEdge * sample.maxEdge * 1000L <= 384L * 384 * 4 * sample.intervalMs)
        }
    }

    @Test fun unnamedTracksUseReadableLabels() {
        assertEquals("Rãnh âm thanh 1", filmTrackLabel("und", "und", "Rãnh âm thanh 1"))
        assertEquals("Phụ đề 2", filmTrackLabel(null, "", "Phụ đề 2"))
        assertEquals("Thuyết minh", filmTrackLabel("Thuyết minh", "vi", "Rãnh âm thanh 1"))
    }

    @Test fun fullscreenAndPipAreIndependentOptIns() {
        val defaults = VideoGestureOptions()
        assertFalse(defaults.alwaysFullscreen)
        assertFalse(defaults.autoPip)
        val fullscreen = defaults.copy(alwaysFullscreen = true)
        assertFalse(fullscreen.autoPip)
        assertTrue(fullscreen.copy(autoPip = true).alwaysFullscreen)
        assertTrue(shouldAutoPip(true, true, false, false))
        assertFalse(shouldAutoPip(false, true, false, false))
        assertFalse(shouldAutoPip(true, false, false, false))
        assertFalse(shouldAutoPip(true, true, true, false))
        assertFalse(shouldAutoPip(true, true, false, true))
    }

    @Test fun pipFollowsLandscapeAndPortraitMediaWithinSupportedBounds() {
        assertEquals(9f / 16f, pipAspect(9f / 16f), .001f)
        assertEquals(16f / 9f, pipAspect(Float.NaN), .001f)
        assertEquals(.42f, pipAspect(.2f), .001f)
        assertEquals(2.38f, pipAspect(4f), .001f)
    }

    @Test fun typingAndClearingKeepTheChosenExtensionEvenAfterReordering() {
        val sources = listOf(SourceOption("a", "Movies"), SourceOption("b", "Movies"))
        val page = VideoState(sources = sources, source = "b", titles = listOf(Title("old", "Old")))
        val results = requireNotNull(page.searchPage("new"))
        assertEquals("b", results.source)
        assertEquals("new", results.query)
        assertTrue(results.titles.isEmpty())
        assertEquals("b", results.copy(sources = sources.reversed()).searchPage("")?.source)
        assertNull(results.copy(sources = sources.take(1)).searchPage("lost"))
        assertNull(results.copy(shelf = VideoShelf.HISTORY).searchPage("ignore"))
        assertNull(results.copy(detailRoute = VideoDetailRoute("a", "item", "b", VideoShelf.HOME,
            "new", emptyList())).searchPage("late"))
    }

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

    @Test fun fifteenSecondJumpsClampAtEdgesAndRejectUnknownDuration() {
        assertEquals(0L, videoJumpTarget(900L, 80_000L, false))
        assertEquals(40_000L, videoJumpTarget(25_000L, 80_000L, true))
        assertEquals(10_000L, videoJumpTarget(25_000L, 80_000L, false))
        assertEquals(80_000L, videoJumpTarget(78_000L, 80_000L, true))
        assertEquals(Long.MAX_VALUE, videoJumpTarget(Long.MAX_VALUE - 5, Long.MAX_VALUE, true))
        assertNull(videoJumpTarget(3000L, -1L, true))
        assertNull(videoJumpTarget(3000L, 0L, false))
    }

    @Test fun verticalAdjustmentsRespectDirectionAndLimits() {
        assertEquals(0.75f, videoDragLevel(0.5f, -75f, 400), 0.001f)
        assertEquals(0.25f, videoDragLevel(0.5f, 75f, 400), 0.001f)
        assertEquals(0f, videoDragLevel(0.1f, 800f, 400), 0.001f)
        assertEquals(1f, videoDragLevel(0.7f, -800f, 400), 0.001f)
    }

    @Test fun clockReservesHoursOnlyWhenTheFilmNeedsThem() {
        assertEquals("10:51", movieClockLabel(651_000, 3_599_999))
        assertEquals("0:10:51", movieClockLabel(651_000, 7_988_000))
        assertEquals("2:02:17", movieClockLabel(7_337_000, 7_988_000))
        assertEquals("0:59:59", movieClockLabel(3_599_999, 7_988_000))
        assertEquals("1:00:00", movieClockLabel(3_600_000, 7_988_000))
        assertEquals("00:00:00", movieClockLabel(0, 36_000_000))
        assertEquals("00:00", movieClockLabel(-1, -1))
    }

    @Test fun aLateFilmReadCannotStealTheDockFromANewerSession() {
        val film = MiniSession(MiniKind.FILM, "old")
        val audio = MiniSession.reading("story", comic = false, text = false)
        val text = MiniSession.reading("story", comic = false, text = true)
        val comic = MiniSession.reading("comic", comic = true, text = true)
        assertEquals(MiniKind.AUDIO, audio.kind)
        assertEquals(MiniKind.TEXT, text.kind)
        assertEquals(MiniKind.COMIC, comic.kind)
        for (replacement in listOf(audio, text, comic, film.copy(id = "new"), MiniSession.Empty)) {
            assertFalse(film.canRestoreFilm(replacement, true, false, false))
        }
        assertTrue(film.canRestoreFilm(film, true, false, false))
        assertFalse(film.canRestoreFilm(film, false, false, false))
        assertFalse(film.canRestoreFilm(film, true, true, false))
        assertFalse(film.canRestoreFilm(film, true, false, true))
    }

    @Test fun restoredFilmKeepsTheRightEpisodeEvenIfTheListIsMissingOrStale() {
        val mark = Watch("source", Title("id", "Phim"), "two", "Tập 2", 5000, 10000, 1)
        val first = Episode("one", "Tập 1")
        val second = Episode("two", "Tập 2")
        val both = listOf(first, second)
        assertEquals(both, restoreDockFilm(mark, both).episodes)
        for (bad in listOf(emptyList(), listOf(first), listOf(second, second))) {
            assertEquals(listOf(second), restoreDockFilm(mark, bad).episodes)
        }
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
