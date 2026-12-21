package com.metrolist.shared.ui.design.zentro.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.design.zentro.theme.ZentroColors
import com.metrolist.shared.ui.design.zentro.theme.ZentroMotion
import com.metrolist.shared.ui.design.zentro.theme.ZentroShapes
import kotlin.math.roundToInt

@Composable
internal fun ZentroAura(
    highlight: Color?,
    reflected: Color?,
    modifier: Modifier = Modifier,
) {
    if (ZentroMotion.lightweight) {
        Box(modifier.fillMaxSize().background(ZentroColors.background))
        return
    }
    val motion = ZentroMotion.enabled()
    val upper =
        animateColorAsState(
            highlight ?: ZentroColors.background,
            animationSpec = if (motion) tween(ZentroMotion.EXPANSION_MILLIS) else snap(),
            label = "Aura artwork light",
        )
    val lower =
        animateColorAsState(
            reflected ?: ZentroColors.background,
            animationSpec = if (motion) tween(ZentroMotion.EXPANSION_MILLIS) else snap(),
            label = "Aura reflected light",
        )
    val backdrop =
        remember(upper, lower, highlight, reflected) {
            Modifier.drawWithCache {
                val glow =
                    Brush.radialGradient(
                        colors = listOf(upper.value.copy(alpha = 0.36f), upper.value.copy(alpha = 0f)),
                        center = Offset(size.width * 0.28f, size.height * 0.29f),
                        radius = size.maxDimension * 0.68f,
                    )
                val reflection =
                    Brush.radialGradient(
                        colors = listOf(lower.value.copy(alpha = 0.2f), lower.value.copy(alpha = 0f)),
                        center = Offset(size.width, size.height * 0.52f),
                        radius = size.maxDimension * 0.54f,
                    )
                val scrim =
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.24f),
                        0.32f to Color.Transparent,
                        0.68f to Color.Black.copy(alpha = 0.5f),
                        1f to Color.Black.copy(alpha = 0.8f),
                    )

                fun DrawScope.drawAura() {
                    drawRect(ZentroColors.background)
                    drawRect(glow)
                    drawRect(reflection)
                    drawRect(scrim)
                }
                // Bake only settled gradients. Never allocate a bitmap per animation frame.
                if (size.isEmpty() || upper.value != (highlight ?: ZentroColors.background) ||
                    lower.value != (reflected ?: ZentroColors.background)
                ) {
                    onDrawBehind { drawAura() }
                } else {
                    val scale = minOf(1f, 256f / size.maxDimension)
                    val width = (size.width * scale).roundToInt().coerceAtLeast(1)
                    val height = (size.height * scale).roundToInt().coerceAtLeast(1)
                    val image = ImageBitmap(width, height)
                    val canvas = Canvas(image)
                    canvas.scale(width / size.width, height / size.height)
                    CanvasDrawScope().draw(this, layoutDirection, canvas, size) { drawAura() }
                    val destination = IntSize(size.width.roundToInt(), size.height.roundToInt())
                    onDrawBehind { drawImage(image, dstSize = destination) }
                }
            }
        }
    Box(modifier.fillMaxSize().then(backdrop))
}

@Composable
internal fun Modifier.zentroCover(playing: Boolean): Modifier {
    val motion = ZentroMotion.enabled()
    val scale =
        animateFloatAsState(
            targetValue = if (playing || !motion) 1f else 1f - 0.045f * ZentroMotion.intensity,
            animationSpec = if (motion) tween(ZentroMotion.NAVIGATION_MILLIS) else snap(),
            label = "Cover playback depth",
        )
    val albumShape = ZentroShapes.album
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        shape = albumShape
        shadowElevation = if (ZentroMotion.lightweight) 0f else 12.dp.toPx()
    }
}
