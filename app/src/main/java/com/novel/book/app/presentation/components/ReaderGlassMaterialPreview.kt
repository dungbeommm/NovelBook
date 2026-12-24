package com.novel.book.app.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Real, repeatable glass sample, independent of wallpapers or loaded covers.
 * Both modes receive exactly the same source and the same Miuix component
 * material. The colored lines make lens refraction easy to see.
 */
@Composable
internal fun ReaderGlassMaterialPreview(modifier: Modifier = Modifier, cardMaterial: Boolean = false) {
    val backdrop = rememberLayerBackdrop()
    val colors = MiuixTheme.colorScheme
    val cardCorner = 20.dp * (top.yukonga.miuix.kmp.glass.LocalGlassTuning.current.corner / 100f)
    Box(modifier.height(110.dp).clip(RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            drawRect(colors.surfaceContainerHigh)
            val tones = listOf(Color(0xFF4C82F7), Color(0xFF31C6A3), Color(0xFFF2B14E), Color(0xFFAF65E3))
            val w = size.width / 8f
            for (i in 0..7) {
                drawRect(tones[i % tones.size], topLeft = Offset(i * w, 0f), size = Size(w, size.height))
                drawLine(Color.White.copy(alpha = 0.88f), Offset(i * w + w / 3f, 0f),
                    Offset(i * w + w / 3f, size.height), strokeWidth = 2.dp.toPx())
            }
        }
        val sample = Modifier.fillMaxWidth(0.82f).widthIn(max = 360.dp).height(60.dp)
        if (cardMaterial) {
            CompositionLocalProvider(LocalInsideReaderMaterial provides false) {
                Box(sample.then(wallpaperMaterial(
                    colors.surfaceContainer,
                    shape = RoundedCornerShape(cardCorner),
                    explicitBackdrop = backdrop,
                )))
            }
        } else {
            Box(sample.glassPanel(
                backdrop = backdrop,
                shape = GlassShape(30.dp),
                material = GlassNavigationBarDefaults.material(),
                stroke = GlassNavigationBarDefaults.stroke(),
                shading = false,
            ))
        }
    }
}
