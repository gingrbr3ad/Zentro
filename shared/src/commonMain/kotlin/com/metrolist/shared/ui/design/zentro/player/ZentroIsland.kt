package com.metrolist.shared.ui.design.zentro.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.BitmapImage
import com.metrolist.shared.ui.design.zentro.theme.ZentroMotion
import com.metrolist.shared.ui.player.LocalPlayerArtworkHandoff
import com.metrolist.shared.ui.theme.ThemeColorExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Sample the preview already loaded for the sheet. Never issue a second artwork request.
@Composable
internal fun rememberIslandAccent(url: String?): Color {
    val colors = MaterialTheme.colorScheme
    if (ZentroMotion.lightweight) return colors.primary
    val preview =
        LocalPlayerArtworkHandoff.current
            ?.artwork
            ?.collectAsState()
            ?.value
    val image = preview?.takeIf { it.url == url }?.image as? BitmapImage
    val seed by produceState<Color?>(null, image) {
        value =
            if (image == null) {
                null
            } else {
                withContext(Dispatchers.Default) {
                    ThemeColorExtractor().extractSeedColor(image.bitmap)
                }
            }
    }
    val background = colors.surfaceContainerHigh
    val accent = seed ?: colors.primary
    val foreground = if (background.luminance() < 0.18f) Color.White else Color.Black
    val corrected =
        remember(accent, background) {
            var candidate = accent
            val base = background.luminance() + 0.05f
            for (step in 1..10) {
                val ink = candidate.luminance() + 0.05f
                if (maxOf(ink, base) / minOf(ink, base) >= 3f) break
                candidate = lerp(accent, foreground, step / 10f)
            }
            candidate
        }
    return animateColorAsState(
        corrected,
        tween(if (ZentroMotion.enabled()) ZentroMotion.NAVIGATION_MILLIS else 0),
        label = "islandAccent",
    ).value
}

internal fun Modifier.islandProgress(
    accent: Color,
    progress: () -> Float,
): Modifier =
    // Keep progress invalidations separate from the artwork, title and controls.
    graphicsLayer()
        .drawWithContent {
            drawContent()
            val inset = 24.dp.toPx()
            val y = size.height - 5.dp.toPx()
            val start = if (layoutDirection == LayoutDirection.Rtl) size.width - inset else inset
            val end = size.width - start
            val stroke = 2.dp.toPx()
            drawLine(accent.copy(alpha = 0.2f), Offset(start, y), Offset(end, y), stroke, StrokeCap.Round)
            val fraction = progress().coerceIn(0f, 1f)
            if (fraction > 0f) {
                drawLine(accent, Offset(start, y), Offset(start + (end - start) * fraction, y), stroke, StrokeCap.Round)
            }
        }.graphicsLayer()
