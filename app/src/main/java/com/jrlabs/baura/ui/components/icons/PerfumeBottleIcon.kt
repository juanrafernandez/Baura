package com.jrlabs.baura.ui.components.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Frasco de perfume para la pestaña de Mi Colección (PerfumeBottleGlyph en iOS): tapón, cuello y cuerpo en una
 * cuadrícula de 26 puntos, de línea o relleno como los iconos de Material. La barra lo tiñe con su color.
 */
object PerfumeBottleIcon {

    private const val LINE = 1.9f

    val Outlined: ImageVector by lazy { build(filled = false) }
    val Filled: ImageVector by lazy { build(filled = true) }

    private fun PathBuilder.roundRect(x: Float, y: Float, w: Float, h: Float, r: Float) {
        moveTo(x + r, y)
        lineTo(x + w - r, y)
        arcTo(r, r, 0f, false, true, x + w, y + r)
        lineTo(x + w, y + h - r)
        arcTo(r, r, 0f, false, true, x + w - r, y + h)
        lineTo(x + r, y + h)
        arcTo(r, r, 0f, false, true, x, y + h - r)
        lineTo(x, y + r)
        arcTo(r, r, 0f, false, true, x + r, y)
        close()
    }

    private fun build(filled: Boolean): ImageVector {
        val builder = ImageVector.Builder(
            name = if (filled) "PerfumeBottleFilled" else "PerfumeBottleOutlined",
            defaultWidth = 24.dp, defaultHeight = 24.dp,
            viewportWidth = 26f, viewportHeight = 26f
        )
        val black = SolidColor(Color.Black)
        // Cuello (siempre relleno)
        builder.path(fill = black) { moveTo(11.25f, 6f); lineTo(14.75f, 6f); lineTo(14.75f, 9f); lineTo(11.25f, 9f); close() }
        if (filled) {
            builder.path(fill = black) { roundRect(9f, 1.5f, 8f, 4.5f, 1.2f) }
            // Cuerpo con el reflejo del cristal recortado
            builder.path(fill = black, pathFillType = PathFillType.EvenOdd) {
                roundRect(4.5f, 9f, 17f, 15.5f, 3.8f)
                roundRect(7.5f, 12f, 1.8f, 6f, 0.9f)
            }
        } else {
            val half = LINE / 2
            builder.path(stroke = black, strokeLineWidth = LINE, strokeLineJoin = StrokeJoin.Round) {
                roundRect(9f + half, 1.5f + half, 8f - LINE, 4.5f - LINE, 1.2f)
            }
            builder.path(stroke = black, strokeLineWidth = LINE, strokeLineJoin = StrokeJoin.Round) {
                roundRect(4.5f + half, 9f + half, 17f - LINE, 15.5f - LINE, 3.8f - half)
            }
            builder.path(fill = black) { roundRect(8f, 12.5f, 1.6f, 5f, 0.8f) }
        }
        return builder.build()
    }
}
