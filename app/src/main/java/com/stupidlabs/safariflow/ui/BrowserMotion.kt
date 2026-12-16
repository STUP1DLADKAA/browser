package com.stupidlabs.safariflow.ui

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/** Shared interruptible spring for browser chrome and tab layout transitions. */
fun <T> browserSpring(): SpringSpec<T> =
    spring(dampingRatio = 0.84f, stiffness = 520f)

/** Softer spring for larger spatial transitions such as sheets and overlays. */
fun <T> browserSoftSpring(): SpringSpec<T> =
    spring(dampingRatio = 0.90f, stiffness = 360f)
