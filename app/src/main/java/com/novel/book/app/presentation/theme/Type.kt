package com.novel.book.app.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Material 3 Expressive emphasized typography scale:
 * stronger weight contrast on display/headline/title roles with refined tracking
 * and comfortable reading line heights for Vietnamese diacritics.
 */
val AppTypography = Typography().run {
    val f = FontFamily.Default
    copy(
        displaySmall = displaySmall.copy(
            fontFamily = f,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            lineHeight = 42.sp,
            letterSpacing = (-0.5).sp,
        ),
        headlineMedium = headlineMedium.copy(
            fontFamily = f,
            fontWeight = FontWeight.SemiBold,
            fontSize = 26.sp,
            lineHeight = 33.sp,
            letterSpacing = (-0.35).sp,
        ),
        headlineSmall = headlineSmall.copy(
            fontFamily = f,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            lineHeight = 29.sp,
            letterSpacing = (-0.2).sp,
        ),
        titleLarge = titleLarge.copy(
            fontFamily = f,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 27.sp,
            letterSpacing = (-0.1).sp,
        ),
        titleMedium = titleMedium.copy(
            fontFamily = f,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.sp,
        ),
        titleSmall = titleSmall.copy(
            fontFamily = f,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.05.sp,
        ),
        bodyLarge = bodyLarge.copy(
            fontFamily = f,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
        ),
        bodyMedium = bodyMedium.copy(
            fontFamily = f,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        ),
        bodySmall = bodySmall.copy(
            fontFamily = f,
            fontWeight = FontWeight.Normal,
            fontSize = 12.5f.sp,
            lineHeight = 18.sp,
        ),
        labelLarge = labelLarge.copy(
            fontFamily = f,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        ),
        labelMedium = labelMedium.copy(
            fontFamily = f,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
        labelSmall = labelSmall.copy(
            fontFamily = f,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 15.sp,
        ),
    )
}

val OverlineLabel = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.SemiBold,
    fontSize = 11.sp,
    letterSpacing = 1.2.sp,
)
