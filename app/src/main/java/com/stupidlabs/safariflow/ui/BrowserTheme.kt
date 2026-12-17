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
            primary = Color(0xFF64A8FF),
            secondary = Color(0xFFAEAEB2),
            tertiary = Color(0xFF8E8E93),
            background = if (amoled) Color.Black else Color(0xFF1C1C1E),
            surface = if (amoled) Color.Black else Color(0xFF2C2C2E),
            surfaceContainerLowest = if (amoled) Color.Black else Color(0xFF1C1C1E),
            surfaceContainerLow = if (amoled) Color(0xFF08090B) else Color(0xFF2C2C2E),
            surfaceContainerHigh = if (amoled) Color(0xFF111214) else Color(0xFF3A3A3C),
            onSurface = Color(0xFFF5F5F7)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF007AFF),
            secondary = Color(0xFF8E8E93),
            tertiary = Color(0xFF636366),
            background = Color(0xFFF2F2F7),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF1C1C1E)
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
