package com.novel.book.app.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.theme.rememberCoverCornerDp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun RecommendationCard(
    title: String,
    url: String,
    coverUrl: String?,
    width: Dp = 104.dp,
    onClick: () -> Unit,
) {
    val corner = rememberCoverCornerDp()
    Column(
        modifier = Modifier.width(width).noGrayClick(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CoverArt(
            colorHex = CoverDefaults.colorForKey(url),
            imageUrl = coverUrl,
            bookUrl = url,
            modifier = Modifier.fillMaxWidth().aspectRatio(104f / 140f),
            corner = corner.coerceAtMost(12.dp),
            sizeHintPx = 220,
            fallbackKey = url,
        )
        Text(
            text = title,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
