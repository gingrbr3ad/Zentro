package com.metrolist.shared.ui.design.zentro.home

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.canonicalHomeItemId
import com.metrolist.shared.model.isVideoShelf
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.design.zentro.components.ZentroArtwork
import com.metrolist.shared.ui.design.zentro.theme.ZentroMotion
import com.metrolist.shared.ui.design.zentro.theme.ZentroShapes
import com.metrolist.shared.ui.design.zentro.theme.ZentroSpacing
import com.metrolist.shared.ui.screens.HomeShelf
import com.metrolist.shared.ui.screens.HomeShelfStyle
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

private const val MAX_FEATURES = 6

private data class Feature(
    val source: String,
    val item: YTItem,
)

// Sample across visible shelves before taking a second item from the same shelf.
private fun List<HomeShelf>.features(isEnabled: (YTItem) -> Boolean): List<Feature> {
    val groups =
        asSequence()
            .filter { it.style != HomeShelfStyle.SPEED_DIAL && !it.items.isVideoShelf() }
            .map { shelf ->
                shelf.items
                    .asSequence()
                    .filter { it is SongItem || it is AlbumItem || it is PlaylistItem }
                    .filter { !it.isUnavailable && !it.thumbnail.isNullOrBlank() && isEnabled(it) }
                    .take(MAX_FEATURES)
                    .map { Feature(shelf.title, it) }
                    .toList()
            }.filter { it.isNotEmpty() }
            .take(MAX_FEATURES)
            .toList()
    return (0 until MAX_FEATURES)
        .asSequence()
        .flatMap { index -> groups.mapNotNull { it.getOrNull(index) } }
        .distinctBy { canonicalHomeItemId(it.item) }
        .take(MAX_FEATURES)
        .toList()
}

@Composable
fun ZentroSpotlight(
    shelves: List<HomeShelf>,
    explore: Boolean,
    isEnabled: (YTItem) -> Boolean,
    onClick: (YTItem) -> Unit,
    onLongClick: (YTItem) -> Unit,
) {
    val features = remember(shelves, isEnabled) { shelves.features(isEnabled) }
    if (features.isEmpty()) return
    val pager = rememberPagerState { features.size }
    val motion = ZentroMotion.enabled()
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = ZentroSpacing.gap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZentroSpacing.gap),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val inset = if (maxWidth >= 600.dp) ZentroSpacing.section else ZentroSpacing.gutter
            val width = (maxWidth - inset * 2).coerceIn(1.dp, if (explore) 400.dp else 480.dp)
            HorizontalPager(
                state = pager,
                key = { canonicalHomeItemId(features[it].item) },
                pageSize = PageSize.Fixed(width),
                contentPadding = PaddingValues(horizontal = inset),
                pageSpacing = ZentroSpacing.gutter,
            ) { page ->
                val feature = features[page]
                val modifier =
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            if (motion) {
                                val distance = abs(pager.getOffsetDistanceInPages(page)).coerceAtMost(1f)
                                scaleX = 1f - distance * 0.025f * ZentroMotion.intensity
                                scaleY = scaleX
                            } else {
                                scaleX = 1f
                                scaleY = 1f
                            }
                        }.clip(ZentroShapes.cover)
                        .background(colors.surfaceContainerHigh)
                        .combinedClickable(
                            role = Role.Button,
                            onClick = { onClick(feature.item) },
                            onLongClickLabel = stringResource(Res.string.more_options),
                            onLongClick = { onLongClick(feature.item) },
                        )
                if (explore) {
                    Row(
                        modifier.padding(ZentroSpacing.gutter),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ZentroSpacing.gutter),
                    ) {
                        ZentroArtwork(feature.item.thumbnail, Modifier.size((width * 0.34f).coerceAtMost(128.dp)))
                        FeatureLabels(feature, colors.onSurface, colors.primary)
                    }
                } else {
                    Box(modifier.heightIn(min = 216.dp), contentAlignment = Alignment.BottomStart) {
                        AsyncImage(url = feature.item.thumbnail, modifier = Modifier.matchParentSize())
                        Box(
                            Modifier.matchParentSize().background(
                                remember {
                                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.54f), Color.Black.copy(alpha = 0.88f)))
                                },
                            ),
                        )
                        Column(Modifier.padding(ZentroSpacing.section)) {
                            FeatureLabels(feature, Color.White, Color.White)
                        }
                    }
                }
            }
        }
        if (features.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(ZentroSpacing.gap)) {
                repeat(features.size) { index ->
                    val active = index == pager.currentPage
                    Box(
                        Modifier
                            .size(if (active) 24.dp else 6.dp, 6.dp)
                            .background(if (active) colors.primary else colors.outlineVariant, ZentroShapes.pill),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureLabels(
    feature: Feature,
    ink: Color,
    accent: Color,
) {
    val item = feature.item
    val byline =
        remember(item) {
            when (item) {
                is SongItem -> item.artists.joinToString { it.name }
                is AlbumItem -> item.artists.joinToString { it.name }
                is PlaylistItem -> item.author
                else -> null
            }
        }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(feature.source, color = accent, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(item.title, color = ink, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (!byline.isNullOrBlank()) {
            Text(byline, color = ink, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
