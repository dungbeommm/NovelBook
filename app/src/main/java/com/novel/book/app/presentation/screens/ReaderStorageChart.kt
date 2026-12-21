package com.novel.book.app.presentation.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.ReaderIcons
import com.novel.book.app.presentation.theme.LocalUiStyleConfig
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class ReaderStorageBand(val label: String, val description: String, val bytes: Long)

private val StorageBandColors = listOf(
    Color(0xFFCA9404),
    Color(0xFF7258C9),
    Color(0xFF1D6DDA),
    Color(0xFFC3326C),
    Color(0xFF128873),
    Color(0xFFD57412),
)

@Composable
internal fun ReaderStorageChart(
    entries: List<ReaderStorageBand>,
    threshold: Long,
    measured: Boolean,
    onSelect: (Int) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val dark = LocalUiStyleConfig.current.isDark
    val total = entries.sumOf { it.bytes }
    // Above the reminder threshold the whole cylinder shows the measured breakdown.
    val capacity = maxOf(total, threshold, 1L).toDouble()
    val fractions = entries.mapIndexed { index, entry ->
        key(index) {
            animateFloatAsState(
                targetValue = if (measured) (entry.bytes / capacity).toFloat() else 0f,
                animationSpec = tween(720),
                label = "Storage band",
            )
        }
    }
    val bandColors = if (dark) StorageBandColors.map { lerp(it, Color.White, 0.18f) } else StorageBandColors
    val track = colors.surfaceContainerHighest
    val graphDescription = if (measured) {
        "${formatByteSize(total)} đã dùng. Ngưỡng nhắc ${formatByteSize(threshold)}."
    } else {
        "Đang đo dung lượng"
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.weight(0.36f).height(316.dp).semantics { contentDescription = graphDescription }) {
            val left = size.width * 0.12f
            val width = size.width * 0.76f
            val capHeight = minOf(20.dp.toPx(), width * 0.24f)
            val top = capHeight / 2f
            val bottom = size.height - top
            fun oval(centerY: Float, color: Color) {
                drawOval(color, Offset(left, centerY - top), Size(width, capHeight))
            }
            fun cylinderBody(from: Float, to: Float, color: Color) {
                val brush = Brush.horizontalGradient(
                    colors = listOf(lerp(color, Color.White, 0.10f), color, lerp(color, Color.Black, 0.12f)),
                    startX = left,
                    endX = left + width,
                )
                drawRect(brush, Offset(left, from), Size(width, to - from))
            }
            oval(bottom, track)
            cylinderBody(top, bottom, track)
            oval(top, lerp(track, colors.onSurface, 0.06f))
            var edge = bottom
            for (index in entries.indices.reversed()) {
                val next = (edge - (bottom - top) * fractions[index].value).coerceAtLeast(top)
                if (next >= edge) continue
                val color = bandColors[index]
                oval(edge, lerp(color, Color.Black, 0.08f))
                cylinderBody(next, edge, color)
                oval(next, lerp(color, Color.White, 0.14f))
                edge = next
            }
        }
        Column(Modifier.weight(0.64f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            entries.forEachIndexed { index, entry ->
                val managesModels = index == 1
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clickable(role = Role.Button, onClick = { onSelect(index) })
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(8.dp).background(bandColors[index], CircleShape))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(entry.label, color = colors.onSurfaceVariantSummary, style = MiuixTheme.textStyles.body2)
                        Text(if (measured) formatByteSize(entry.bytes) else "—", style = MiuixTheme.textStyles.body1)
                    }
                    Icon(
                        if (managesModels) ReaderIcons.ChevronForward else ReaderIcons.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = colors.onSurfaceVariantActions,
                    )
                }
            }
        }
    }
}
