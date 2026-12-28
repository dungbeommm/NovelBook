package com.novel.book.app.video

import com.novel.book.app.model.Tab
import org.junit.Assert.*
import org.junit.Test

class VideoPresentationPolicyTest {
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
}
