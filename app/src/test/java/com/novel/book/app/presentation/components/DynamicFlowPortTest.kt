package com.novel.book.app.presentation.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicFlowPortTest {
    @Test
    fun lightAndDarkUseDifferentArtworkWashes() {
        val cover = Color(0xFF6688AA)
        val light = dynamicFlowBackgroundColor(null, dark = false, accent = cover)
        val dark = dynamicFlowBackgroundColor(null, dark = true, accent = cover)

        assertTrue(light.red > cover.red)
        assertTrue(dark.red < cover.red)
        assertEquals(0.44f, dynamicFlowPrimaryWashColor(light, dark = false).alpha, 0.002f)
        assertEquals(0.24f, dynamicFlowPrimaryWashColor(dark, dark = true).alpha, 0.002f)
        assertNotEquals(dynamicFlowSecondaryWashColor(true), dynamicFlowSecondaryWashColor(false))
    }

    @Test
    fun motionUsesIndependentLayersAndThrottlesBackgroundFrames() {
        val initial = dynamicFlowLayerMotion(0, layer = 0, axis = 0)
        val later = dynamicFlowLayerMotion(5_000, layer = 0, axis = 0)
        assertNotEquals(initial, later)
        assertNotEquals(later, dynamicFlowLayerMotion(5_000, layer = 1, axis = 0))
        assertTrue(shouldRenderDynamicFlowFrame(null, 0))
        assertFalse(shouldRenderDynamicFlowFrame(0, 16_666_667))
        assertTrue(shouldRenderDynamicFlowFrame(0, 33_333_333))
    }
}
