package com.lowindex.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom Swiss architectural hairline icons (1.5dp stroke, square caps, miter joins).
 * Avoids pulling in material-icons-extended for tiny APK size.
 */
object LowindexIcons {

    val Search: ImageVector by lazy {
        ImageVector.Builder(
            name = "Search",
            defaultWidth = 18.dp,
            defaultHeight = 18.dp,
            viewportWidth = 18f,
            viewportHeight = 18f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter,
            ) {
                // Circle center (7.75, 7.75), radius 5.25
                moveTo(13f, 7.75f)
                arcTo(5.25f, 5.25f, 0f, isMoreThanHalf = true, isPositiveArc = true, 2.5f, 7.75f)
                arcTo(5.25f, 5.25f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13f, 7.75f)
                close()
                moveTo(11.8f, 11.8f)
                lineTo(15.75f, 15.75f)
            }
        }.build()
    }

    val BookmarkOutline: ImageVector by lazy {
        ImageVector.Builder(
            name = "BookmarkOutline",
            defaultWidth = 18.dp,
            defaultHeight = 18.dp,
            viewportWidth = 18f,
            viewportHeight = 18f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter,
            ) {
                moveTo(3.5f, 2.5f)
                horizontalLineTo(14.5f)
                verticalLineTo(15.5f)
                lineTo(9f, 11.75f)
                lineTo(3.5f, 15.5f)
                close()
            }
        }.build()
    }

    val BookmarkFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "BookmarkFilled",
            defaultWidth = 18.dp,
            defaultHeight = 18.dp,
            viewportWidth = 18f,
            viewportHeight = 18f,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter,
            ) {
                moveTo(3.5f, 2.5f)
                horizontalLineTo(14.5f)
                verticalLineTo(15.5f)
                lineTo(9f, 11.75f)
                lineTo(3.5f, 15.5f)
                close()
            }
        }.build()
    }

    val Close: ImageVector by lazy {
        ImageVector.Builder(
            name = "Close",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Square,
            ) {
                moveTo(3.5f, 3.5f)
                lineTo(12.5f, 12.5f)
                moveTo(12.5f, 3.5f)
                lineTo(3.5f, 12.5f)
            }
        }.build()
    }

    val ArrowBack: ImageVector by lazy {
        ImageVector.Builder(
            name = "ArrowBack",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter,
            ) {
                moveTo(13.5f, 8f)
                horizontalLineTo(3f)
                moveTo(7.25f, 3.75f)
                lineTo(3f, 8f)
                lineTo(7.25f, 12.25f)
            }
        }.build()
    }
}
