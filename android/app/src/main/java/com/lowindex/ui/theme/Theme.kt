package com.lowindex.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lowindex.data.AppThemeMode

val LocalLowindexPalette = staticCompositionLocalOf { DarkVoidPalette }

@Composable
private fun animateToken(target: Color, reducedMotion: Boolean, label: String): Color =
    if (reducedMotion) {
        target
    } else {
        animateColorAsState(
            targetValue = target,
            animationSpec = tween(LowindexMotion.PolarityMs, easing = LowindexMotion.EaseOut),
            label = label,
        ).value
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LowindexTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK_VOID,
    fontScale: Float = 1.0f,
    serifBody: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { isSystemReducedMotion(context) }
    val target = if (themeMode == AppThemeMode.DARK_VOID) DarkVoidPalette else ArchivalPaperPalette

    val palette = LowindexPalette(
        background = animateToken(target.background, reducedMotion, "background"),
        surface = animateToken(target.surface, reducedMotion, "surface"),
        ink = animateToken(target.ink, reducedMotion, "ink"),
        inkSecondary = animateToken(target.inkSecondary, reducedMotion, "inkSecondary"),
        inkMuted = animateToken(target.inkMuted, reducedMotion, "inkMuted"),
        divider = animateToken(target.divider, reducedMotion, "divider"),
        accent = target.accent,
        isDark = target.isDark,
    )

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            background = palette.background,
            surface = palette.surface,
            onBackground = palette.ink,
            onSurface = palette.ink,
            primary = palette.ink,
            onPrimary = palette.background,
            secondary = palette.inkSecondary,
            onSecondary = palette.background,
            outline = palette.divider,
            error = palette.accent,
        )
    } else {
        lightColorScheme(
            background = palette.background,
            surface = palette.surface,
            onBackground = palette.ink,
            onSurface = palette.ink,
            primary = palette.ink,
            onPrimary = palette.background,
            secondary = palette.inkSecondary,
            onSecondary = palette.background,
            outline = palette.divider,
            error = palette.accent,
        )
    }

    val restrainedRipple = remember(palette.ink) {
        RippleConfiguration(
            color = palette.ink,
            rippleAlpha = RippleAlpha(
                draggedAlpha = 0.08f,
                focusedAlpha = 0.08f,
                hoveredAlpha = 0.05f,
                pressedAlpha = 0.09f,
            ),
        )
    }

    val typography = remember(fontScale, serifBody) {
        buildLowindexTypography(scale = fontScale, serifBody = serifBody)
    }

    CompositionLocalProvider(
        LocalLowindexPalette provides palette,
        LocalReducedMotion provides reducedMotion,
        LocalRippleConfiguration provides restrainedRipple,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}

/**
 * Vector-sharp Swiss grid mark matching the lowindex app icon:
 * 3 left horizontal bars, 2 right shorter bars, and 1 vermilion dot at row 3 right.
 */
@Composable
fun LowindexMark(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    val palette = LocalLowindexPalette.current
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val rowH = h * 0.22f
        val gapY = h * 0.09f
        val startY = (h - (3 * rowH + 2 * gapY)) / 2f
        val leftW = w * 0.61f
        val gapX = w * 0.07f
        val rightX = leftW + gapX
        val rightW = w - rightX

        for (i in 0..2) {
            val y = startY + i * (rowH + gapY)
            drawRect(
                color = palette.ink,
                topLeft = Offset(0f, y),
                size = Size(leftW, rowH),
            )
        }
        for (i in 0..1) {
            val y = startY + i * (rowH + gapY)
            drawRect(
                color = palette.ink,
                topLeft = Offset(rightX, y),
                size = Size(rightW, rowH),
            )
        }
        val dotRadius = rowH * 0.54f
        val dotY = startY + 2 * (rowH + gapY) + rowH / 2f
        val dotX = rightX + dotRadius
        drawCircle(
            color = palette.accent,
            radius = dotRadius,
            center = Offset(dotX, dotY),
        )
    }
}
