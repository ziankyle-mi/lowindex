package com.lowindex.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lowindex.R

@OptIn(ExperimentalTextApi::class)
val LowindexSansFamily = FontFamily(
    Font(
        resId = R.font.inter_variable,
        weight = FontWeight.Normal,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(400),
            FontVariation.Setting("opsz", 16f),
        ),
    ),
    Font(
        resId = R.font.inter_variable,
        weight = FontWeight.Medium,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(500),
            FontVariation.Setting("opsz", 16f),
        ),
    ),
    Font(
        resId = R.font.inter_variable,
        weight = FontWeight.SemiBold,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(600),
            FontVariation.Setting("opsz", 24f),
        ),
    ),
    Font(
        resId = R.font.inter_variable,
        weight = FontWeight.Bold,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(700),
            FontVariation.Setting("opsz", 32f),
        ),
    ),
)

@OptIn(ExperimentalTextApi::class)
val LowindexMonoFamily = FontFamily(
    Font(
        resId = R.font.jetbrains_mono_variable,
        weight = FontWeight.Normal,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(400),
        ),
    ),
    Font(
        resId = R.font.jetbrains_mono_variable,
        weight = FontWeight.Medium,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(500),
        ),
    ),
)

/**
 * 4-step reading scale matching Swiss Ledger (S, M, L, XL).
 */
val ReadingScaleSteps = listOf(
    0.90f to "S",
    1.00f to "M",
    1.12f to "L",
    1.25f to "XL",
)

fun buildLowindexTypography(scale: Float = 1.0f, serifBody: Boolean = false): Typography {
    val bodyFamily = if (serifBody) FontFamily.Serif else LowindexSansFamily
    val bodyLeadingMultiplier = if (serifBody) 1.62f else 1.58f
    val bodyLargeSize = 15.5f * scale
    val bodyMediumSize = 14f * scale

    return Typography(
        displayLarge = TextStyle(
            fontFamily = LowindexSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (28f * scale).sp,
            lineHeight = (33f * scale).sp,
            letterSpacing = (-0.8f * scale).sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = LowindexSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (20f * scale).sp,
            lineHeight = (26f * scale).sp,
            letterSpacing = (-0.4f * scale).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = LowindexSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15.5f * scale).sp,
            lineHeight = (21f * scale).sp,
            letterSpacing = (-0.2f).sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = bodyLargeSize.sp,
            lineHeight = (bodyLargeSize * bodyLeadingMultiplier).sp,
            letterSpacing = 0.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = bodyMediumSize.sp,
            lineHeight = (bodyMediumSize * 1.50f).sp,
            letterSpacing = 0.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = LowindexMonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (12.5f * scale).sp,
            lineHeight = (16f * scale).sp,
            letterSpacing = 0.3.sp,
            fontFeatureSettings = "tnum",
        ),
        labelMedium = TextStyle(
            fontFamily = LowindexMonoFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (12f * scale).sp,
            lineHeight = (16f * scale).sp,
            letterSpacing = 0.4.sp,
            fontFeatureSettings = "tnum",
        ),
        labelSmall = TextStyle(
            fontFamily = LowindexMonoFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (11f * scale).sp,
            lineHeight = (15f * scale).sp,
            letterSpacing = 0.5.sp,
            fontFeatureSettings = "tnum",
        ),
    )
}
