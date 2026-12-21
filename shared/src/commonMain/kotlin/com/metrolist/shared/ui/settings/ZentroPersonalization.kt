package com.metrolist.shared.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.constants.ZentroAlbumRadiusKey
import com.metrolist.shared.constants.ZentroAnimationIntensityKey
import com.metrolist.shared.constants.ZentroLightweightKey
import com.metrolist.shared.constants.ZentroReducedMotionKey
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.appearance_player_style
import com.metrolist.shared.generated.resources.appearance_player_style_description
import com.metrolist.shared.generated.resources.artwork
import com.metrolist.shared.generated.resources.audio_quality
import com.metrolist.shared.generated.resources.downloads
import com.metrolist.shared.generated.resources.settings_more_options
import com.metrolist.shared.generated.resources.settings_navigation_gestures
import com.metrolist.shared.generated.resources.settings_navigation_gestures_description
import com.metrolist.shared.generated.resources.zentro_album_radius
import com.metrolist.shared.generated.resources.zentro_downloads_summary
import com.metrolist.shared.generated.resources.zentro_intensity
import com.metrolist.shared.generated.resources.zentro_intensity_summary
import com.metrolist.shared.generated.resources.zentro_lightweight
import com.metrolist.shared.generated.resources.zentro_lightweight_summary
import com.metrolist.shared.generated.resources.zentro_motion
import com.metrolist.shared.generated.resources.zentro_motion_bold
import com.metrolist.shared.generated.resources.zentro_motion_standard
import com.metrolist.shared.generated.resources.zentro_motion_subtle
import com.metrolist.shared.generated.resources.zentro_personalization
import com.metrolist.shared.generated.resources.zentro_personalization_summary
import com.metrolist.shared.generated.resources.zentro_radius_value
import com.metrolist.shared.generated.resources.zentro_reduce_motion
import com.metrolist.shared.generated.resources.zentro_reduce_motion_summary
import com.metrolist.shared.generated.resources.zentro_sound_summary
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun SettingsUiRegistryBuilder.registerZentroPersonalization(host: SharedSettingsHost) {
    val settings = Settings.shared
    page(
        id = SettingsPageId.PERSONALIZATION,
        title = stringResource(Res.string.zentro_personalization),
        subtitle = stringResource(Res.string.zentro_personalization_summary),
        icon = MetrolistIcons.Outlined.Tune,
        tone = SettingsTone.PURPLE,
    ) {
        group("covers", stringResource(Res.string.artwork)) {
            val radius = settings.zentroAlbumRadius.coerceIn(0, 32)
            slider(
                id = ZentroAlbumRadiusKey,
                title = stringResource(Res.string.zentro_album_radius),
                valueLabel = stringResource(Res.string.zentro_radius_value, radius),
                value = radius.toFloat(),
                range = 0f..32f,
                steps = 7,
                valueFormatter = { stringResource(Res.string.zentro_radius_value, it.roundToInt()) },
                preview = {
                    Box(
                        Modifier.size(96.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(it.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            MetrolistIcons.Rounded.MusicNote,
                            null,
                            Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                },
            ) { settings.zentroAlbumRadius = it.roundToInt().coerceIn(0, 32) }
            if (SettingsPageId.PLAYER_STYLE in host.availablePages) {
                navigation(
                    "personalPlayer",
                    stringResource(Res.string.appearance_player_style),
                    SettingsPageId.PLAYER_STYLE,
                    stringResource(Res.string.appearance_player_style_description),
                )
            }
            navigation(
                "personalNavigation",
                stringResource(Res.string.settings_navigation_gestures),
                SettingsPageId.APPEARANCE_NAVIGATION,
                stringResource(Res.string.settings_navigation_gestures_description),
            )
        }
        group("motion", stringResource(Res.string.zentro_motion)) {
            val choices =
                listOf(
                    SettingsChoice("50", stringResource(Res.string.zentro_motion_subtle)),
                    SettingsChoice("100", stringResource(Res.string.zentro_motion_standard)),
                    SettingsChoice("150", stringResource(Res.string.zentro_motion_bold)),
                )
            val intensity = choices.firstOrNull { it.id == settings.zentroAnimationIntensity.toString() } ?: choices[1]
            choice(
                id = ZentroAnimationIntensityKey,
                title = stringResource(Res.string.zentro_intensity),
                description = stringResource(Res.string.zentro_intensity_summary),
                valueLabel = intensity.label,
                choices = choices,
                selectedChoiceId = intensity.id,
                enabled = !settings.zentroReducedMotion && !settings.zentroLightweight,
            ) { settings.zentroAnimationIntensity = it.toInt() }
            switch(
                id = ZentroReducedMotionKey,
                title = stringResource(Res.string.zentro_reduce_motion),
                description = stringResource(Res.string.zentro_reduce_motion_summary),
                checked = settings.zentroReducedMotion,
            ) { settings.zentroReducedMotion = it }
            switch(
                id = ZentroLightweightKey,
                title = stringResource(Res.string.zentro_lightweight),
                description = stringResource(Res.string.zentro_lightweight_summary),
                checked = settings.zentroLightweight,
            ) { settings.zentroLightweight = it }
        }
    }
}

@Composable
internal fun SettingsUiRegistry.withZentroPlaybackPages(): SettingsUiRegistry {
    val more = stringResource(Res.string.settings_more_options)
    val split =
        withSubpage(
            SettingsPageId.PLAYER,
            SettingsPageId.AUDIO_QUALITY,
            stringResource(Res.string.audio_quality),
            stringResource(Res.string.zentro_sound_summary),
            more,
            itemIds = setOf("audioQuality", "audioNormalization", "loudnessLevel"),
        ).withSubpage(
            SettingsPageId.PLAYER,
            SettingsPageId.DOWNLOADS,
            stringResource(Res.string.downloads),
            stringResource(Res.string.zentro_downloads_summary),
            more,
            itemIds = setOf("autoDownloadOnLike", "autoDownloadSavedCollections", "autoDownloadPlaylistAdditions"),
        )
    return split.copy(
        pages =
            split.pages.map { page ->
                when (page.id) {
                    SettingsPageId.AUDIO_QUALITY -> page.copy(icon = MetrolistIcons.Outlined.Headphones)
                    SettingsPageId.DOWNLOADS -> page.copy(icon = MetrolistIcons.Outlined.Download, tone = SettingsTone.CYAN)
                    else -> page
                }
            },
    )
}
