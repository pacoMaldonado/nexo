package com.maldolabs.nexo.templates

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.allient.folio.PagePaper
import kotlin.math.max
import kotlin.math.min

/**
 * Draws [NexoSections] dividers. Horizontal sizes are fractions of the page's width and vertical ones of its height, so
 * a page, a thumbnail and a PDF export match; a circle uses the width. The paper's colour shows through everything that
 * is not part of the design, and lines are pushed to stay legible on dark paper.
 */
internal object NexoSectionRenderer {
    private val local = ThreadLocal.withInitial { Tools() }
    private class Tools { val paint = Paint(Paint.ANTI_ALIAS_FLAG); val path = Path(); val rect = RectF(); val radii = FloatArray(8) }

    /** Draws [template] and returns true, or returns false when it is not a divider. */
    fun draw(canvas: Canvas, template: String, w: Float, h: Float, paper: String): Boolean {
        val (design, colour) = NexoSections.parse(template) ?: return false
        val tools = local.get()!!
        val paint = tools.paint.apply { reset(); isAntiAlias = true; strokeCap = Paint.Cap.ROUND }
        val rect = tools.rect
        val u = min(w, h) / 100f
        val paperArgb = PagePaper.argb(paper)
        val strong = PagePaper.legible(paper, colour.strong, 2.5f)
        val soft = colour.margin
        val mid = PagePaper.legible(paper, blend(colour.strong, Color.WHITE, .45f), 1.6f)
        val light = PagePaper.legible(paper, blend(colour.strong, Color.WHITE, .72f), 1.25f)
        val rule = PagePaper.ruleColour(paper, w < 700f)
        val thin = max(1f, .22f * u)
        fun x(f: Float) = w * f / 100f
        fun y(f: Float) = h * f / 100f
        fun line(x1: Float, x2: Float, at: Float, colour: Int, width: Float = thin) {
            paint.style = Paint.Style.STROKE; paint.color = colour; paint.strokeWidth = width
            canvas.drawLine(x(x1), y(at), x(x2), y(at), paint)
        }
        fun fill(left: Float, top: Float, right: Float, bottom: Float, colour: Int, radius: Float = 0f) {
            paint.style = Paint.Style.FILL; paint.color = colour
            rect.set(left, top, right, bottom); canvas.drawRoundRect(rect, radius, radius, paint)
        }
        fun outline(left: Float, top: Float, right: Float, bottom: Float, colour: Int, radius: Float, width: Float = thin) {
            paint.style = Paint.Style.STROKE; paint.color = colour; paint.strokeWidth = width
            rect.set(left, top, right, bottom); canvas.drawRoundRect(rect, radius, radius, paint)
        }
        fun rules(from: Float, to: Float, step: Float, left: Float = 9f, right: Float = 91f) {
            var at = from
            while (at < to) { line(left, right, at, rule, max(.75f, .14f * u)); at += step }
        }
        when (design) {
            // A coloured band at the top with lines for the title, a date and a time; ruled below.
            "band" -> {
                fill(0f, 0f, w, y(36f), soft)
                fill(0f, y(36f), w, y(36f) + 1.2f * u, strong)
                line(9f, 91f, 21f, mid)
                outline(x(9f), y(26f), x(33f), y(32f), mid, 1.2f * u)
                outline(x(36f), y(26f), x(52f), y(32f), mid, 1.2f * u)
                rules(50f, 94f, 6f)
            }
            // Title and date, then the whole page is a list of attendees with a box to tick each.
            "meeting" -> {
                line(8f, 92f, 12f, strong, 2.2f * thin)
                line(8f, 48f, 19f, mid)
                line(8f, 92f, 24f, light, 1.6f * thin)
                fill(x(5.2f), y(27.5f), x(5.2f) + .75f * u, y(93.5f), strong, .4f * u)
                for (row in 0 until 12) {
                    val at = 30.5f + row * 5.65f
                    outline(x(9f), y(at - 2.2f), x(13.4f), y(at - 2.2f) + (x(13.4f) - x(9f)), mid, .7f * u)
                    line(15f, 91f, at + .6f, light)
                }
            }
            // A coloured tab on the right edge, like a binder divider, with lines for the topic and a date.
            "tab" -> {
                // Rounded on the page side only: the tab runs off the edge.
                tools.radii.fill(0f); tools.radii[0] = 2.5f * u; tools.radii[1] = 2.5f * u; tools.radii[6] = 2.5f * u; tools.radii[7] = 2.5f * u
                rect.set(x(87f), y(6f), w + 4f * u, y(30f))
                tools.path.apply { rewind(); addRoundRect(rect, tools.radii, Path.Direction.CW) }
                paint.style = Paint.Style.FILL; paint.color = strong; canvas.drawPath(tools.path, paint)
                paint.style = Paint.Style.STROKE; paint.color = soft; paint.strokeWidth = .4f * u
                canvas.drawLine(x(87f), 0f, x(87f), h, paint)
                line(9f, 78f, 20f, mid)
                line(9f, 52f, 27f, light)
                rules(40f, 92f, 6f, right = 78f)
            }
            // A large circle for the session's number, lines for the title and date, and a split rule under them.
            "number" -> {
                val r = x(15f)
                paint.style = Paint.Style.STROKE; paint.color = strong; paint.strokeWidth = .5f * u
                canvas.drawCircle(x(9f) + r, y(9f) + r, r, paint)
                line(45f, 91f, 17f, mid)
                line(45f, 72f, 24f, light)
                val at = max(y(33f), y(9f) + 2 * r + 2 * u)
                paint.style = Paint.Style.STROKE; paint.strokeWidth = .5f * u; paint.strokeCap = Paint.Cap.BUTT
                paint.color = soft; canvas.drawLine(x(9f), at, x(91f), at, paint)
                paint.color = strong; canvas.drawLine(x(9f), at, x(39f), at, paint)
                paint.strokeCap = Paint.Cap.ROUND
            }
            // A card in the middle of a lightly tinted page, like a cover.
            "card" -> {
                canvas.drawColor(blend(soft, paperArgb, .55f))
                fill(x(12f), y(30f), x(88f), y(60f), paperArgb, 3f * u)
                outline(x(12f), y(30f), x(88f), y(60f), light, 3f * u)
                fill(x(44f), y(33f), x(56f), y(33f) + .7f * u, strong, .35f * u)
                line(20f, 80f, 47f, mid)
                line(32f, 68f, 54f, light)
            }
            // Curves of colour in two corners, lighter than the band.
            "shapes" -> {
                val sx = w / 100f; val sy = h / 160f
                paint.style = Paint.Style.FILL
                tools.path.apply { rewind(); moveTo(0f, 0f); lineTo(100 * sx, 0f); lineTo(100 * sx, 30 * sy); quadTo(60 * sx, 44 * sy, 0f, 22 * sy); close() }
                paint.color = soft; canvas.drawPath(tools.path, paint)
                tools.path.apply { rewind(); moveTo(58 * sx, 0f); lineTo(100 * sx, 0f); lineTo(100 * sx, 20 * sy); quadTo(82 * sx, 26 * sy, 58 * sx, 0f); close() }
                paint.color = strong; canvas.drawPath(tools.path, paint)
                paint.color = blend(soft, paperArgb, .5f); canvas.drawCircle(86 * sx, h - 10 * sy, 22 * sx, paint)
                paint.color = light; canvas.drawCircle(96 * sx, h - 20 * sy, 9 * sx, paint)
                line(9f, 80f, 31f, mid)
                line(9f, 48f, 37.5f, light)
            }
        }
        return true
    }

    private fun blend(from: Int, to: Int, amount: Float): Int = Color.rgb(
        (Color.red(from) * (1 - amount) + Color.red(to) * amount).toInt(),
        (Color.green(from) * (1 - amount) + Color.green(to) * amount).toInt(),
        (Color.blue(from) * (1 - amount) + Color.blue(to) * amount).toInt())
}
