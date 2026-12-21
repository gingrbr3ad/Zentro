@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.design.zentro.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.design.zentro.theme.ZentroMotion
import com.metrolist.shared.ui.design.zentro.theme.ZentroShapes
import com.metrolist.shared.ui.design.zentro.theme.ZentroSpacing
import com.metrolist.shared.ui.navigation.AdaptiveNavigationItem
import kotlin.math.roundToInt

val ZentroExploreIcon: ImageVector by lazy {
    ImageVector
        .Builder("ZentroExplore", 24.dp, 24.dp, 24f, 24f)
        .apply {
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f) {
                moveTo(12f, 2f)
                arcToRelative(10f, 10f, 0f, true, true, 0f, 20f)
                arcToRelative(10f, 10f, 0f, true, true, 0f, -20f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(17.7f, 6.3f)
                lineTo(14f, 14f)
                lineTo(6.3f, 17.7f)
                lineTo(10f, 10f)
                close()
            }
        }.build()
}

@Composable
internal fun <T> ZentroNavigationBar(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    itemModifier: @Composable (T) -> Modifier,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val duration = if (ZentroMotion.enabled()) ZentroMotion.NAVIGATION_MILLIS else 0
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val position = animateFloatAsState(selectedIndex.toFloat(), tween(duration), label = "tabPosition")
    Box(
        modifier
            .windowInsetsPadding(ShortNavigationBarDefaults.windowInsets)
            .padding(horizontal = ZentroSpacing.gutter, vertical = ZentroSpacing.gap),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 84.dp * items.size + 16.dp).fillMaxWidth(),
            shape = ZentroShapes.pill,
            color = colors.surfaceContainerHigh.copy(alpha = 0.96f),
            shadowElevation = 2.dp,
        ) {
            BoxWithConstraints(Modifier.padding(ZentroSpacing.gap)) {
                val slot = maxWidth / items.size
                Box(
                    Modifier
                        .offset { IntOffset((position.value * slot.toPx()).roundToInt(), 0) }
                        .width(slot)
                        .height(ZentroSpacing.touchTarget)
                        .padding(horizontal = 3.dp)
                        .background(colors.primary, ZentroShapes.pill),
                )
                Row(Modifier.fillMaxWidth().selectableGroup()) {
                    items.forEachIndexed { index, item ->
                        val selected = index == selectedIndex
                        val tint by animateColorAsState(
                            if (selected) colors.onPrimary else colors.onSurfaceVariant,
                            tween(duration),
                            label = "tabTint",
                        )
                        val scale =
                            animateFloatAsState(
                                if (selected || duration == 0) 1f else 1f - 0.08f * ZentroMotion.intensity,
                                tween(duration),
                                label = "tabIcon",
                            )
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(ZentroSpacing.touchTarget)
                                    .clip(ZentroShapes.pill)
                                    .then(itemModifier(item.key))
                                    .selectable(selected, role = Role.Tab, onClick = { onSelect(item.key) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.icon,
                                contentDescription = item.label,
                                tint = tint,
                                modifier =
                                    Modifier.size(26.dp).graphicsLayer {
                                        scaleX = scale.value
                                        scaleY = scale.value
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}
