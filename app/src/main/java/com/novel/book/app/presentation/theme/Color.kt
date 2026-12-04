package com.novel.book.app.presentation.theme

import androidx.compose.ui.graphics.Color

/** Parse a #rrggbb / #aarrggbb hex string into a Compose Color (safe fallback). */
fun hex(value: String, fallback: Color = Color(0xFF9575CD)): Color = try {
    val s = value.removePrefix("#")
    when (s.length) {
        6 -> Color(0xFF000000 or s.toLong(16))
        8 -> Color(s.toLong(16))
        else -> fallback
    }
} catch (e: Exception) {
    fallback
}

/**
 * Pure-black OLED surface ladder keeping elevated cards clearly distinguishable
 * above the #000000 canvas.
 */
object AmoledSurfacePalette {
    val Background = Color.Black
    val Surface = Color.Black
    val SurfaceContainerLowest = Color.Black
    val SurfaceContainerLow = Color(0xFF0A0A0D)
    val SurfaceContainer = Color(0xFF121216)
    val SurfaceContainerHigh = Color(0xFF1A1A20)
    val SurfaceContainerHighest = Color(0xFF23232B)
}

/** Style-specific atmospheric backdrop, card, and border tokens across all 6 UI styles. */
object UiStyleColors {
    object LiquidGlass {
        val LightBgStart = Color(0xFFE0F2FE)
        val LightBgMid = Color(0xFFEDE9FE)
        val LightBgEnd = Color(0xFFFEF3C7)
        val LightGlowSky = Color(0xFF7DD3FC)
        val LightGlowViolet = Color(0xFFC4B5FD)
        val LightGlowPeach = Color(0xFFFDBA74)

        val DarkBgStart = Color(0xFF0B1220)
        val DarkBgMid = Color(0xFF16182C)
        val DarkBgEnd = Color(0xFF1C1528)
        val DarkGlowSky = Color(0xFF38BDF8)
        val DarkGlowViolet = Color(0xFFA855F7)
        val DarkGlowPink = Color(0xFFF472B6)

        val DarkCardBase = Color(0xFF1E293B)
        val AmoledCardBase = Color(0xFF111622)
        val LightShadow = Color(0xFF0F172A)
    }

    object Claymorphism {
        val LightBgStart = Color(0xFFEEF4FF)
        val LightBgMid = Color(0xFFE5EEFF)
        val LightBgEnd = Color(0xFFDCE9FF)

        val DarkBgStart = Color(0xFF172033)
        val DarkBgMid = Color(0xFF141C2E)
        val DarkBgEnd = Color(0xFF121929)
        val AmoledBgEnd = Color(0xFF060910)

        val LightCard = Color(0xFFF6F9FF)
        val LightCardElevated = Color(0xFFFFFFFF)
        val DarkCard = Color(0xFF1B2438)
        val DarkCardElevated = Color(0xFF212B42)
        val AmoledCard = Color(0xFF121622)
        val AmoledCardElevated = Color(0xFF191F30)
        val LightShadow = Color(0xFF1E40AF)
        val DarkBorder = Color(0xFF94A3B8)
    }

    object Flat {
        val LightBg = Color(0xFFFAF5F0)
        val DarkBg = Color(0xFF14171F)
        val LightCard = Color(0xFFFFFFFF)
        val DarkCard = Color(0xFF1B202C)
        val DarkCardElevated = Color(0xFF222836)
        val AmoledCard = Color(0xFF0E1117)
        val AmoledCardElevated = Color(0xFF171C26)
        val LightOutline = Color(0xFF64748B)
        val DarkOutline = Color(0xFF94A3B8)
    }

    object Aquamorphic {
        val LightBgTop = Color(0xFFEAF4FA)
        val LightBgMid = Color(0xFFF3F6F9)
        val LightBgEnd = Color(0xFFEEF5F8)
        val LightGlow = Color(0xFF7DD3FC)

        val DarkBgTop = Color(0xFF0B0E14)
        val DarkBgEnd = Color(0xFF0D151E)
        val DarkGlow = Color(0xFF0EA5E9)

        val DarkCard = Color(0xFF161A22)
        val AmoledCard = Color(0xFF0F131A)
        val LightShadow = Color(0xFF0EA5E9)
        val LightBorder = Color(0xFF0F172A)
    }

    object Minimalist {
        val LightBg = Color(0xFFF6F8F3)
        val DarkBg = Color(0xFF0E100D)
        val LightCard = Color(0xFFFFFFFF)
        val DarkCard = Color(0xFF181A17)
        val AmoledCard = Color(0xFF0C0D0B)
        val LightInk = Color(0xFF18181B)
        val DarkInk = Color(0xFFF4F4F5)
    }
}


