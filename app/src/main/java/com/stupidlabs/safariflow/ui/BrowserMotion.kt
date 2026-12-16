package com.stupidlabs.safariflow.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/** Interruptible spring for compact browser controls and cards. */
fun <T> browserSpring(): SpringSpec<T> =
    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 650f)

/** Lower-stiffness spring for larger spatial and container transitions. */
fun <T> browserSoftSpring(): SpringSpec<T> =
    spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 360f)
