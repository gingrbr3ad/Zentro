package com.metrolist.shared.ui.design.zentro.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.queue_jump_to_current
import com.metrolist.shared.ui.design.zentro.theme.ZentroMotion
import com.metrolist.shared.ui.design.zentro.theme.ZentroSpacing
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ZentroQueueJump(
    list: LazyListState,
    currentIndex: Int,
) {
    val scope = rememberCoroutineScope()
    val motion = ZentroMotion.enabled()
    FilledTonalIconButton(
        onClick = {
            scope.launch {
                if (motion) list.animateScrollToItem(currentIndex) else list.scrollToItem(currentIndex)
            }
        },
        modifier = Modifier.size(ZentroSpacing.touchTarget),
    ) {
        Icon(MetrolistIcons.Rounded.MusicNote, stringResource(Res.string.queue_jump_to_current))
    }
}

@Composable
internal fun ZentroQueuePlaybackOverlay(playing: Boolean) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.48f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (playing) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(28.dp),
        )
    }
}
