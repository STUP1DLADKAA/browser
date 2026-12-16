package com.stupidlabs.safariflow.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Opaque tonal surface: intentionally no alpha blending or backdrop blur. */
@Composable
fun Modifier.browserMaterialSurface(radius: Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .shadow(1.dp, shape, clip = false)
        .background(MaterialTheme.colorScheme.surfaceContainerLow, shape)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
}
