package com.metrolist.shared.ui.design.zentro.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.PlayerSheetContainerState
import com.metrolist.shared.ui.design.zentro.theme.ZentroMotion
import com.metrolist.shared.ui.player.LocalPlayerArtworkHandoff
import com.metrolist.shared.ui.player.LocalPlayerTrackArtwork
import kotlin.math.roundToInt

// Sheet-local coordinates keep the artwork aligned with a drag, even when the
// whole sheet is translated for navigation insets or a cancelled expansion.
internal class IslandArtworkTransition(
    val sheet: PlayerSheetContainerState,
    private val progress: () -> Float,
) {
    class Endpoint(
        val url: String,
        val bitmap: ImageBitmap?,
        val radius: Dp,
    ) {
        var bounds by mutableStateOf<Rect?>(null)
    }

    var source by mutableStateOf<Endpoint?>(null)
    var target by mutableStateOf<Endpoint?>(null)
    private val mask = Path()

    fun moving(): Boolean {
        val fraction = progress()
        if (fraction <= 0f || fraction >= 1f) return false
        val start = source ?: return false
        val end = target ?: return false
        return start.url == end.url && start.bounds != null && end.bounds != null && end.bitmap != null
    }

    fun DrawScope.paint() {
        if (!moving()) return
        val start = source ?: return
        val end = target ?: return
        val image = end.bitmap ?: return
        val fraction = progress()
        val rect = lerp(start.bounds ?: return, end.bounds ?: return, fraction)
        val radius = start.radius + (end.radius - start.radius) * fraction
        val edge = minOf(image.width, image.height)
        mask.reset()
        mask.addRoundRect(RoundRect(rect, CornerRadius(radius.toPx())))
        clipPath(mask) {
            drawImage(
                image = image,
                srcOffset = IntOffset((image.width - edge) / 2, (image.height - edge) / 2),
                srcSize = IntSize(edge, edge),
                dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
                dstSize = IntSize(rect.width.roundToInt().coerceAtLeast(1), rect.height.roundToInt().coerceAtLeast(1)),
            )
        }
    }
}

@Composable
internal fun Modifier.islandArtworkSource(url: String?): Modifier = islandEndpoint(url, null, true, 12.dp)

@Composable
internal fun Modifier.islandArtworkTarget(radius: Dp): Modifier {
    val track = LocalPlayerTrackArtwork.current ?: return this
    return islandEndpoint(track.url, track.bitmap, false, radius)
}

@Composable
private fun Modifier.islandEndpoint(
    url: String?,
    bitmap: ImageBitmap?,
    source: Boolean,
    radius: Dp,
): Modifier {
    val transition = LocalPlayerArtworkHandoff.current?.transition ?: return this
    if (url == null || !ZentroMotion.enabled()) return this
    val endpoint = remember(url, bitmap, radius) { IslandArtworkTransition.Endpoint(url, bitmap, radius) }
    DisposableEffect(transition, endpoint) {
        if (source) transition.source = endpoint else transition.target = endpoint
        onDispose {
            if (transition.source === endpoint) transition.source = null
            if (transition.target === endpoint) transition.target = null
        }
    }
    return onGloballyPositioned { child ->
        val parent = transition.sheet.coordinates
        if (parent != null && parent.isAttached && child.isAttached) {
            endpoint.bounds = parent.localBoundingBoxOf(child, clipBounds = false).takeUnless { it.isEmpty }
        }
    }.drawWithContent {
        if (!transition.moving()) drawContent()
    }
}
