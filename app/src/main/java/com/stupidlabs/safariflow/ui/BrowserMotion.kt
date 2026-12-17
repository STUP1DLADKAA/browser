package com.stupidlabs.safariflow.ui

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/** Interruptible motion tuned for a connected, physical response rather than a rigid snap. */
fun <T> browserSpring(): SpringSpec<T> =
    spring(dampingRatio = 0.78f, stiffness = 520f)

/** Softer, longer-travel spring for large surfaces and continuous toolbar morphs. */
fun <T> browserSoftSpring(): SpringSpec<T> =
    spring(dampingRatio = 0.84f, stiffness = 390f)
