package com.stupidlabs.safariflow.ui

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Material You colors with wallpaper-derived schemes on Android 12+. */
fun browserColorScheme(context: Context, dark: Boolean, dynamic: Boolean): ColorScheme {
    if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    return if (dark) {
        darkColorScheme(
            primary = Color(0xFFB2C9F5),
            secondary = Color(0xFFC1C7D8),
            tertiary = Color(0xFFD6BDE7),
            background = Color(0xFF111318),
            surface = Color(0xFF191C22),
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
}
