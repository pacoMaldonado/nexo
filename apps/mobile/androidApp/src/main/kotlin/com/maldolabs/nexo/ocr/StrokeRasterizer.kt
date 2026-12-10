package com.maldolabs.nexo.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.createBitmap
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Draws handwriting for an image reader: black lines of even width on solid white with a margin, scaled so a line of
 * writing is about [LINE_PX] pixels tall. Pen pressure, colour and brush are left out on purpose: they only add noise.
 */
object StrokeRasterizer {
    const val PADDING_PX = 28
    private const val LINE_PX = 96f
    private const val MAX_SIDE_PX = 2400f

    /**
     * [strokes] are lists of points as `x0, y0, x1, y1, …` in any one unit. The caller owns the returned bitmap and
     * recycles it. Null when there is nothing to draw.
     */
    fun render(strokes: List<FloatArray>): Bitmap? {
        var left = Float.MAX_VALUE; var top = Float.MAX_VALUE; var right = -Float.MAX_VALUE; var bottom = -Float.MAX_VALUE
        strokes.forEach { points ->
            for (i in 0 until points.size - 1 step 2) {
                left = min(left, points[i]); right = max(right, points[i])
                top = min(top, points[i + 1]); bottom = max(bottom, points[i + 1])
            }
        }
        if (left > right) return null
        val width = max(right - left, 1f)
        val height = max(bottom - top, 1f)
        val scale = min(LINE_PX / height, 8f).let { min(it, MAX_SIDE_PX / width) }.let { min(it, MAX_SIDE_PX / height) }
        val penPx = (min(height, width) * scale / 16f).coerceIn(2.5f, 7f)
        val bitmap = createBitmap(ceil(width * scale).toInt() + 2 * PADDING_PX, ceil(height * scale).toInt() + 2 * PADDING_PX)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = penPx
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        fun x(value: Float) = (value - left) * scale + PADDING_PX
        fun y(value: Float) = (value - top) * scale + PADDING_PX
        val path = Path()
        strokes.forEach { points ->
            if (points.size < 2) return@forEach
            if (points.size < 4) { canvas.drawPoint(x(points[0]), y(points[1]), paint); return@forEach }
            path.rewind()
            path.moveTo(x(points[0]), y(points[1]))
            for (i in 2 until points.size - 1 step 2) path.lineTo(x(points[i]), y(points[i + 1]))
            canvas.drawPath(path, paint)
        }
        return bitmap
    }
}
