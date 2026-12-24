package com.kyant.backdrop.catalog.components

import com.kyant.backdrop.highlight.Highlight
import top.yukonga.miuix.kmp.glass.GlassTuning
import top.yukonga.miuix.kmp.glass.liquidHighlight

internal fun dockHighlight(tuning: GlassTuning, progress: Float): Highlight? =
    liquidHighlight(tuning, alpha = progress)
