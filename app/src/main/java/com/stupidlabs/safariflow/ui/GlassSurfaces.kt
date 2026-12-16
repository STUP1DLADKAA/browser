package com.stupidlabs.safariflow.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * Lightweight glass treatment for browser chrome.
 *
 * Uses translucent tonal gradients and a restrained specular edge instead of
 * blurring the live WebView. This keeps the effect inexpensive while scrolling.
 */
fun Modifier.browserGlassSurface(dark: Boolean, radius: Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    val base = if (dark) BrowserPalette.darkGlassBase.copy(alpha = 0.91f)
        else BrowserPalette.lightGlassBase.copy(alpha = 0.86f)
    val tint = if (dark) BrowserPalette.darkGlassTint.copy(alpha = 0.24f)
        else BrowserPalette.lightGlassTint.copy(alpha = 0.56f)
    val edge = if (dark) BrowserPalette.darkGlassEdge.copy(alpha = 0.20f)
        else BrowserPalette.lightGlassEdge.copy(alpha = 0.22f)

    return this
        .shadow(if (dark) 9.dp else 7.dp, shape, clip = false)
        .background(
            Brush.linearGradient(
                colors = listOf(base, tint, base.copy(alpha = if (dark) 0.96f else 0.94f)),
                start = Offset.Zero,
                end = Offset(900f, 1100f)
            ),
            shape
        )
        .border(
            1.dp,
            Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = if (dark) 0.22f else 0.78f), edge),
                start = Offset.Zero,
                end = Offset(700f, 900f)
            ),
            shape
        )
        .drawBehind {
            drawLine(
                color = Color.White.copy(alpha = if (dark) 0.13f else 0.58f),
                start = Offset(16.dp.toPx(), 0.8.dp.toPx()),
                end = Offset(size.width - 16.dp.toPx(), 0.8.dp.toPx()),
                strokeWidth = 0.8.dp.toPx()
            )
        }
}
