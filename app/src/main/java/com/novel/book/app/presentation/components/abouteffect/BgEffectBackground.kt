// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.novel.book.app.presentation.components.abouteffect

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.novel.book.app.presentation.useReaderWideLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.floor

@Composable
internal fun BgEffectBackground(
    dynamicBackground: Boolean,
    modifier: Modifier = Modifier,
    bgModifier: Modifier = Modifier,
    isFullSize: Boolean = false,
    effectBackground: Boolean = true,
    isOs3Effect: Boolean = true,
    alpha: () -> Float = { 1f },
    maxFrameRate: Int = 60,
    colorOverrides: List<Color?> = emptyList(),
    content: @Composable (BoxScope.() -> Unit),
) {
    if (com.novel.book.app.engine.RenderRecovery.restricted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        val colors = MiuixTheme.colorScheme
        Box(
            modifier = modifier.background(Brush.verticalGradient(listOf(colors.surfaceContainerHigh, colors.surface))),
            content = content,
        )
        return
    }
    Box(
        modifier = modifier,
    ) {
        val surface = MiuixTheme.colorScheme.surface
        val deviceType = if (useReaderWideLayout()) DeviceType.PAD else DeviceType.PHONE
        val isDarkTheme = surface.luminance() < 0.5f
        val painter = remember(isOs3Effect) { BgEffectPainter(isOs3Effect) }

        val preset = remember(deviceType, isDarkTheme, isOs3Effect, colorOverrides) {
            val original = BgEffectConfig.get(deviceType, isDarkTheme, isOs3Effect)
            if (colorOverrides.all { it == null }) original else original.copy(
                colors1 = original.colors1.withOverrides(colorOverrides),
                colors2 = original.colors2.withOverrides(colorOverrides),
                colors3 = original.colors3.withOverrides(colorOverrides),
            )
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        var isResumed by remember(lifecycleOwner) {
            mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        }
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, _ ->
                isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        val activeAnimation = dynamicBackground && isResumed
        val colorStage = remember { Animatable(0f) }

        LaunchedEffect(activeAnimation, preset) {
            if (!activeAnimation) return@LaunchedEffect
            val animatesColors = preset.colors1 !== preset.colors2 || preset.colors2 !== preset.colors3
            if (!animatesColors) return@LaunchedEffect

            var targetStage = floor(colorStage.value) + 1f
            while (isActive) {
                delay((preset.colorInterpPeriod * 500).toLong())
                colorStage.animateTo(
                    targetValue = targetStage,
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 35f),
                )
                targetStage += 1f
            }
        }

        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .then(bgModifier)
                .bgEffectDraw(
                    painter = painter,
                    preset = preset,
                    deviceType = deviceType,
                    isDarkTheme = isDarkTheme,
                    surface = surface,
                    effectBackground = effectBackground,
                    isFullSize = isFullSize,
                    playing = activeAnimation,
                    maxFrameRate = maxFrameRate,
                    colorStage = { colorStage.value },
                    alpha = alpha,
                ),
        )
        content()
    }
}

private fun FloatArray.withOverrides(overrides: List<Color?>): FloatArray = copyOf().also { colors ->
    overrides.forEachIndexed { index, color ->
        if (color != null) {
            val offset = index * 4
            // Keep some of the original shade so light/dark presets and color transitions remain distinct.
            val strength = color.alpha * 0.75f
            colors[offset] += (color.red - colors[offset]) * strength
            colors[offset + 1] += (color.green - colors[offset + 1]) * strength
            colors[offset + 2] += (color.blue - colors[offset + 2]) * strength
        }
    }
}
