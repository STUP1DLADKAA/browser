package com.stupidlabs.safariflow.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/** Crisp, interruptible motion for compact browser controls. */
fun <T> browserSpring(): SpringSpec<T> =
    spring(dampingRatio = 0.88f, stiffness = 1050f)

/** Quick, restrained spring for larger browser surfaces and toolbar transitions. */
fun <T> browserSoftSpring(): SpringSpec<T> =
    spring(dampingRatio = 0.92f, stiffness = 720f)
