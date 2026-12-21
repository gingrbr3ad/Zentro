package com.metrolist.shared.ui.design.zentro.browse

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import coil3.BitmapImage
import com.metrolist.shared.settings.useZentroThemeDefaults
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.design.zentro.theme.ZentroMotion
import com.metrolist.shared.ui.theme.ThemeColorExtractor
import com.metrolist.shared.utils.rememberCachedArtworkPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun useZentroBrowse(): Boolean = useZentroThemeDefaults && !LocalIsTv.current

internal fun Color.contrastingInk(): Color = if (luminance() > 0.179f) Color.Black else Color.White

// Use the cover already decoded by the source row. Direct links can open without a preview.
@Composable
internal fun rememberBrowseAccent(url: String?): Color {
    val palette = MaterialTheme.colorScheme
    if (ZentroMotion.lightweight) return palette.primary
    val preview = rememberCachedArtworkPreview(url, url)?.second?.image as? BitmapImage
    val seed by key(preview) {
        produceState<Color?>(null, preview) {
            if (preview != null) {
                value =
                    withContext(Dispatchers.Default) {
                        ThemeColorExtractor().extractSeedColor(preview.bitmap)
                    }
            }
        }
    }
    return remember(seed, palette) {
        val origin = seed ?: return@remember palette.primary
        val surface = palette.surface.luminance() + 0.05f
        val target = if (surface > 0.23f) Color.Black else Color.White
        for (step in 0..10) {
            val candidate = lerp(origin, target, step / 10f)
            val ink = candidate.luminance() + 0.05f
            if (maxOf(surface, ink) / minOf(surface, ink) >= 4.5f) return@remember candidate
        }
        palette.primary
    }
}

internal fun Modifier.coverLight(
    accent: Color,
    horizontal: Boolean,
): Modifier =
    drawWithCache {
        val light =
            Brush.radialGradient(
                listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0f)),
                center = Offset(size.width * (if (horizontal) 0.22f else 0.5f), size.height * 0.25f),
                radius = size.width * (if (horizontal) 0.5f else 0.75f),
            )
        onDrawBehind { drawRect(light) }
    }

@Composable
internal fun ZentroEmptyArtwork(search: Boolean) {
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.size(112.dp)) {
        val unit = size.width / 112f
        val ink = colors.primary
        val disc = Offset(60f * unit, 49f * unit)
        drawCircle(ink.copy(alpha = 0.09f), 54f * unit)
        rotate(-12f) {
            drawRoundRect(ink.copy(alpha = 0.24f), Offset(17f, 25f) * unit, Size(62f, 62f) * unit, CornerRadius(13f * unit))
        }
        drawCircle(ink, 35f * unit, disc)
        for (radius in listOf(22f, 27f, 31f)) {
            drawCircle(colors.onPrimary.copy(alpha = 0.36f), radius * unit, disc, style = Stroke(unit))
        }
        drawCircle(colors.onPrimary, 13f * unit, disc)
        drawCircle(ink, 4f * unit, disc)
        if (search) {
            val lens = Offset(37f, 68f) * unit
            drawLine(colors.onSurface, lens, Offset(14f, 91f) * unit, 7f * unit, StrokeCap.Round)
            drawCircle(colors.surface, 17f * unit, lens)
            drawCircle(colors.onSurface, 17f * unit, lens, style = Stroke(5f * unit))
        } else {
            drawRoundRect(colors.secondary, Offset(16f, 63f) * unit, Size(54f, 27f) * unit, CornerRadius(9f * unit))
            for (y in listOf(73f, 80f)) {
                drawLine(colors.onSecondary, Offset(28f, y) * unit, Offset(58f, y) * unit, 3f * unit, StrokeCap.Round)
            }
        }
    }
}
