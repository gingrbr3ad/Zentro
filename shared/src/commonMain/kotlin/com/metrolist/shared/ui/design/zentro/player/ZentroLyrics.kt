package com.metrolist.shared.ui.design.zentro.player

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

// Follow the line's resolved visual edge, including right-aligned duet verses.
internal fun Modifier.zentroLyricFocus(
    alignment: TextAlign,
    accent: Color,
    strength: () -> Float,
): Modifier =
    drawWithCache {
        val centered = alignment == TextAlign.Center
        val right = alignment == TextAlign.Right
        val edge = if (right) size.width else 0f
        val glow =
            Brush.horizontalGradient(
                colors = listOf(accent.copy(alpha = 0.12f), accent.copy(alpha = 0f)),
                startX = edge,
                endX = size.width * 0.5f,
            )
        val thickness = 3.dp.toPx()
        val length = minOf(28.dp.toPx(), size.height * 0.58f)
        val marker = if (centered) Size(length, thickness) else Size(thickness, length)
        val origin =
            when {
                centered -> Offset((size.width - length) / 2f, size.height - 6.dp.toPx())
                right -> Offset(size.width - 6.dp.toPx(), (size.height - length) / 2f)
                else -> Offset(3.dp.toPx(), (size.height - length) / 2f)
            }
        onDrawBehind {
            val alpha = strength().coerceIn(0f, 1f)
            if (alpha > 0f) {
                if (!centered) drawRoundRect(glow, cornerRadius = CornerRadius(12.dp.toPx()), alpha = alpha)
                drawRoundRect(accent, origin, marker, CornerRadius(thickness), alpha = alpha)
            }
        }
    }
