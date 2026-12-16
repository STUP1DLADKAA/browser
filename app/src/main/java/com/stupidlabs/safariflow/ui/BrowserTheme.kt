package com.stupidlabs.safariflow.ui

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Material You wallpaper colors, opaque fallbacks and optional accent presets. */
fun browserColorScheme(
    context: Context,
    dark: Boolean,
    dynamic: Boolean,
    amoled: Boolean = false,
    accentPreset: String = "blue"
): ColorScheme {
    val base = if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) {
        darkColorScheme(
            primary = Color(0xFFB2C9F5),
            secondary = Color(0xFFC1C7D8),
            tertiary = Color(0xFFD6BDE7),
            background = if (amoled) Color.Black else Color(0xFF111318),
            surface = if (amoled) Color.Black else Color(0xFF191C22),
            surfaceContainerLowest = if (amoled) Color.Black else Color(0xFF101216),
            surfaceContainerLow = if (amoled) Color(0xFF08090B) else Color(0xFF1D2026),
            surfaceContainerHigh = if (amoled) Color(0xFF111214) else Color(0xFF292D35),
            onSurface = Color(0xFFE2E2E9)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF315FA8),
            secondary = Color(0xFF53627A),
            tertiary = Color(0xFF6B577D),
            background = Color(0xFFF7F8FC),
            surface = Color(0xFFFDFBFF),
            onSurface = Color(0xFF191C22)
        )
    }
    val accent = when (accentPreset) {
        "violet" -> Color(0xFF7655C8)
        "green" -> Color(0xFF287A58)
        "orange" -> Color(0xFFB45B24)
        else -> base.primary
    }
    val container = when (accentPreset) {
        "violet" -> if (dark) Color(0xFF34245B) else Color(0xFFEADDFF)
        "green" -> if (dark) Color(0xFF173F2E) else Color(0xFFD6F4E2)
        "orange" -> if (dark) Color(0xFF542D17) else Color(0xFFFFE2CF)
        else -> base.primaryContainer
    }
    return base.copy(primary = accent, primaryContainer = container)
}
