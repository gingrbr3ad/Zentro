package com.metrolist.shared.ui.design.zentro.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.design.zentro.theme.ZentroMotion
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
internal fun ZentroPlayPauseIcon(
    playing: Boolean,
    pressed: Boolean,
    description: String,
    compact: Boolean,
) {
    val motion = ZentroMotion.enabled()
    val scale =
        animateFloatAsState(
            if (pressed && motion) 1f - 0.14f * ZentroMotion.intensity else 1f,
            animationSpec = if (motion) tween(ZentroMotion.FEEDBACK_MILLIS) else snap(),
            label = "Play press",
        )
    Box(
        Modifier
            .semantics { contentDescription = description }
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
    ) {
        Crossfade(
            targetState = playing,
            animationSpec = if (motion) tween(ZentroMotion.FEEDBACK_MILLIS) else snap(),
            label = "Playback state",
        ) { active ->
            Icon(
                if (active) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 28.dp else 40.dp),
            )
        }
    }
}

@Composable
internal fun Modifier.zentroFavorite(liked: Boolean): Modifier {
    if (!ZentroMotion.enabled()) return this
    val scale =
        animateFloatAsState(
            if (liked) 1f + 0.15f * ZentroMotion.intensity else 1f,
            animationSpec = tween(ZentroMotion.FEEDBACK_MILLIS),
            label = "Favorite state",
        )
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
