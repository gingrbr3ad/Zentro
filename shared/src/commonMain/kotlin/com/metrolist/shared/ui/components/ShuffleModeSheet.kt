package com.metrolist.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.shuffle_disabled_message
import com.metrolist.shared.generated.resources.shuffle_enabled_message
import com.metrolist.shared.generated.resources.shuffle_intelligent_summary
import com.metrolist.shared.generated.resources.shuffle_mode_failed
import com.metrolist.shared.generated.resources.shuffle_mode_intelligent
import com.metrolist.shared.generated.resources.shuffle_mode_off
import com.metrolist.shared.generated.resources.shuffle_mode_smart
import com.metrolist.shared.generated.resources.shuffle_mode_standard
import com.metrolist.shared.generated.resources.shuffle_off_summary
import com.metrolist.shared.generated.resources.shuffle_pick_mode
import com.metrolist.shared.generated.resources.shuffle_smart_message
import com.metrolist.shared.generated.resources.shuffle_smart_summary
import com.metrolist.shared.generated.resources.shuffle_standard_summary
import com.metrolist.shared.playback.shuffle.ShuffleMode
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.ModalBottomSheet as MaterialBottomSheet

@Composable
internal fun ShuffleMode.shuffleLabel(): String =
    stringResource(
        when (this) {
            ShuffleMode.OFF -> Res.string.shuffle_mode_off
            ShuffleMode.STANDARD -> Res.string.shuffle_mode_standard
            ShuffleMode.INTELLIGENT -> Res.string.shuffle_mode_intelligent
            ShuffleMode.SMART -> Res.string.shuffle_mode_smart
        },
    )

class ShuffleControls internal constructor(
    internal val mode: StateFlow<ShuffleMode>,
    internal val open: () -> Unit,
    internal val toggle: (() -> Unit) -> Unit,
)

val LocalShuffleControls = compositionLocalOf<ShuffleControls?> { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberShuffleControls(
    mode: StateFlow<ShuffleMode>,
    onSelect: (ShuffleMode) -> Boolean,
    snackbar: SnackbarHostState,
): ShuffleControls {
    var open by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val failed = stringResource(Res.string.shuffle_mode_failed)
    val messages =
        ShuffleMode.entries.associateWith {
            when (it) {
                ShuffleMode.OFF -> stringResource(Res.string.shuffle_disabled_message)
                ShuffleMode.SMART -> stringResource(Res.string.shuffle_smart_message)
                else -> stringResource(Res.string.shuffle_enabled_message, it.shuffleLabel())
            }
        }
    val feedback = remember { mutableStateOf<Job?>(null) }

    fun notifyMode(selected: ShuffleMode?) {
        feedback.value?.cancel()
        feedback.value =
            scope.launch {
                snackbar.showSnackbar(selected?.let(messages::get) ?: failed)
            }
    }
    if (open) {
        val selected by mode.collectAsState()
        MaterialBottomSheet(onDismissRequest = { open = false }) {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup().padding(bottom = 16.dp)) {
                Text(
                    stringResource(Res.string.shuffle_pick_mode),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
                ShuffleMode.entries.forEach { option ->
                    val checked = option == selected
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .selectable(checked, role = Role.RadioButton) {
                                    open = false
                                    if (!checked) notifyMode(option.takeIf { onSelect(option) })
                                }.padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ShuffleGlyph(option, if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(Modifier.weight(1f)) {
                            Text(option.shuffleLabel(), style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(
                                    when (option) {
                                        ShuffleMode.OFF -> Res.string.shuffle_off_summary
                                        ShuffleMode.STANDARD -> Res.string.shuffle_standard_summary
                                        ShuffleMode.INTELLIGENT -> Res.string.shuffle_intelligent_summary
                                        ShuffleMode.SMART -> Res.string.shuffle_smart_summary
                                    },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        RadioButton(selected = checked, onClick = null)
                    }
                }
            }
        }
    }
    return remember(mode, messages, failed, snackbar) {
        ShuffleControls(mode, { open = true }) { toggle ->
            val before = mode.value
            toggle()
            if (mode.value != before) notifyMode(mode.value)
        }
    }
}

@Composable
private fun ShuffleGlyph(
    mode: ShuffleMode,
    tint: Color,
    size: Dp = 24.dp,
    label: String? = null,
) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        val glyph = if (mode == ShuffleMode.SMART) Modifier.align(Alignment.BottomStart).size(size * 0.8f) else Modifier.size(size)
        Icon(MetrolistIcons.Rounded.Shuffle, label, glyph, tint)
        if (mode == ShuffleMode.SMART) {
            Icon(MetrolistIcons.Outlined.AutoAwesome, null, Modifier.align(Alignment.TopEnd).size(size * 0.48f), tint)
        }
    }
}

@Composable
fun ShuffleModeButton(
    controls: ShuffleControls,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    background: Color = Color.Transparent,
    iconSize: Dp = 24.dp,
    active: Color = MaterialTheme.colorScheme.primary,
    inactive: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val selected by controls.mode.collectAsState()
    val mode = if (checked) selected else ShuffleMode.OFF
    val description = mode.shuffleLabel()
    Box(
        modifier
            .clip(shape)
            .background(background)
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onLongClickLabel = stringResource(Res.string.shuffle_pick_mode),
                onLongClick = controls.open,
                onClick = { controls.toggle(onToggle) },
            ).semantics { stateDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (checked) active else inactive
        ShuffleGlyph(mode, if (enabled) tint else tint.copy(alpha = 0.38f), iconSize, stringResource(Res.string.shuffle))
    }
}
