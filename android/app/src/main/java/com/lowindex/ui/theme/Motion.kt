package com.lowindex.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Zian Kyle signature exponential ease-out motion tokens (shared with lowfreq & still_launcher).
 * Fast initial response, decisive damped settle, zero cartoon overshoot.
 */
object LowindexMotion {
    val EaseOut: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    const val MicroMs: Int = 130
    const val SettleMs: Int = 220
    const val PolarityMs: Int = 240

    val StandardSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    val QuickSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )
}

val LocalReducedMotion = staticCompositionLocalOf { false }

fun isSystemReducedMotion(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
}.getOrDefault(false)
