/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import android.app.LocaleManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import com.metrolist.shared.settings.Settings
import android.os.LocaleList as AndroidLocaleList

@Composable
internal actual fun systemLocaleList(): LocaleList {
    val context = LocalContext.current
    val androidLocales =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context
                .getSystemService(LocaleManager::class.java)
                ?.systemLocales
                ?.takeUnless(AndroidLocaleList::isEmpty)
        } else {
            null
        } ?: Resources.getSystem().configuration.locales
    val tags =
        (0 until androidLocales.size())
            .map { androidLocales[it].toLanguageTag() }
            .filter { it.isNotBlank() && it != "und" }
    return if (tags.isEmpty()) LocalLocaleList.current else LocaleList(tags.map(::Locale))
}

@Composable
actual fun localeAwareSystemFontFamily(languageTag: String): FontFamily = FontFamily.Default

@Suppress("SameReturnValue")
actual class ThemeColorExtractor {
    actual fun extractSeedColor(image: Any): Color {
        val bitmap = image as? Bitmap ?: return DefaultThemeColor
        val source =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return DefaultThemeColor
            } else {
                bitmap
            }
        try {
            // The sampler visits pixels in row order and skips rows on large covers.
            val width = source.width
            val row = IntArray(width)
            var lastRow = -1
            return selectArtworkSeedColor(width, source.height) { x, y ->
                if (y != lastRow) {
                    source.getPixels(row, 0, width, 0, y, width, 1)
                    lastRow = y
                }
                row[x]
            }
        } finally {
            if (source !== bitmap) source.recycle()
        }
    }

    actual fun isArtworkBright(image: Any): Boolean = false
}

@Composable
internal actual fun rememberReducedMotion(): Boolean = Settings.shared.zentroReducedMotion || Settings.shared.zentroLightweight
