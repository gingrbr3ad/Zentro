@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.design.zentro.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.useZentroThemeDefaults
import com.metrolist.shared.ui.theme.MdSpacing
import com.metrolist.shared.ui.theme.rememberReducedMotion

object ZentroColors {
    val background = Color(0xFF08080A)
    val surface = Color(0xFF141416)
    val elevated = Color(0xFF1C1C20)
    val violet = Color(0xFFA78BFA)
    val cyan = Color(0xFF67E8F9)
    val secondaryText = Color(0xFFA1A1AA)
    val inactiveIcon = Color(0xFF71717A)

    // Surface is the existing app's full-window canvas. Containers sit on top of it.
    val dark =
        darkColorScheme(
            primary = violet,
            onPrimary = Color(0xFF180B35),
            primaryContainer = Color(0xFF392568),
            onPrimaryContainer = Color(0xFFEAE0FF),
            secondary = cyan,
            onSecondary = Color(0xFF002E35),
            secondaryContainer = Color(0xFF113D47),
            onSecondaryContainer = Color(0xFFB2F4FF),
            tertiary = Color(0xFFE3B7FF),
            background = background,
            onBackground = Color.White,
            surface = background,
            onSurface = Color.White,
            surfaceDim = background,
            surfaceBright = Color(0xFF323238),
            surfaceContainerLowest = background,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = elevated,
            surfaceContainerHighest = Color(0xFF25252B),
            surfaceVariant = elevated,
            onSurfaceVariant = secondaryText,
            outline = inactiveIcon,
            outlineVariant = Color(0xFF34343B),
            inverseSurface = Color(0xFFF4F3F8),
            inverseOnSurface = surface,
            inversePrimary = Color(0xFF6038BD),
        )

    val light =
        lightColorScheme(
            primary = Color(0xFF6038BD),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFEAE0FF),
            onPrimaryContainer = Color(0xFF301358),
            secondary = Color(0xFF006775),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFB2F4FF),
            onSecondaryContainer = Color(0xFF002E35),
            background = Color(0xFFFAF9FD),
            onBackground = surface,
            surface = Color(0xFFFAF9FD),
            onSurface = surface,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF5F4F9),
            surfaceContainer = Color(0xFFF0EFF5),
            surfaceContainerHigh = Color(0xFFEAE9F1),
            surfaceContainerHighest = Color(0xFFE4E2EC),
            surfaceVariant = Color(0xFFEAE9F1),
            onSurfaceVariant = Color(0xFF54535E),
            outline = Color(0xFF696875),
            outlineVariant = Color(0xFFD8D6E1),
            inverseSurface = elevated,
            inverseOnSurface = Color.White,
            inversePrimary = violet,
        )
}

object ZentroSpacing {
    val gap = MdSpacing.xs
    val gutter = MdSpacing.sm
    val section = MdSpacing.md
    val touchTarget = 48.dp
    val thumbnail = 56.dp
}

object ZentroShapes {
    val albumRadius get() =
        if (useZentroThemeDefaults) {
            Settings.shared.zentroAlbumRadius
                .coerceIn(0, 32)
                .dp
        } else {
            24.dp
        }
    val album get() = RoundedCornerShape(albumRadius)
    val compact = RoundedCornerShape(12.dp)
    val artwork = RoundedCornerShape(20.dp)
    val cover = RoundedCornerShape(24.dp)
    val pill = CircleShape
    val material =
        Shapes(
            extraSmall = compact,
            small = RoundedCornerShape(16.dp),
            medium = artwork,
            large = cover,
            extraLarge = RoundedCornerShape(32.dp),
        )
}

object ZentroMotion {
    val intensity get() = if (useZentroThemeDefaults) Settings.shared.zentroAnimationIntensity.coerceIn(50, 150) / 100f else 1f
    val lightweight get() = useZentroThemeDefaults && Settings.shared.zentroLightweight
    const val FEEDBACK_MILLIS = 150
    const val NAVIGATION_MILLIS = 240
    const val EXPANSION_MILLIS = 380

    @Composable
    fun enabled(): Boolean {
        val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        return scale > 0f && !rememberReducedMotion()
    }
}

object ZentroTypography {
    fun resolve(base: Typography): Typography =
        base.copy(
            headlineLarge = base.headlineLarge.copy(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
            headlineMedium = base.headlineMedium.copy(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
            headlineSmall = base.headlineSmall.copy(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
            titleLarge = base.titleLarge.copy(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
            titleMedium = base.titleMedium.copy(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
            bodyMedium = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
            bodySmall = base.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
            labelMedium = base.labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp),
        )
}

@Composable
fun ZentroTheme(
    colorScheme: ColorScheme,
    typography: Typography,
    motionScheme: MotionScheme,
    content: @Composable () -> Unit,
) {
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        typography = remember(typography) { ZentroTypography.resolve(typography) },
        shapes = ZentroShapes.material,
        motionScheme = motionScheme,
        content = content,
    )
}
