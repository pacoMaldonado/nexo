package com.maldolabs.nexo.templates

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.allient.folio.PagePaper
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Draws [NexoPaper] templates. Every size is a fraction of the page's shorter side, so a page, a thumbnail, a wide page
 * and a PDF export all get the same layout; nothing is a bitmap. The writing area and the boxes take the paper's
 * colour, so dark paper stays dark inside a coloured margin, and the ruling is pushed to stay legible on it.
 * The title header has a title box and a date box above the writing area; the date header keeps only the date box, in
 * the writing area's top corner (the rules stop short of it); the open header has the writing area alone.
 */
internal object NexoTemplateRenderer {
    private val local = ThreadLocal.withInitial { Tools() }
    private class Tools { val paint = Paint(Paint.ANTI_ALIAS_FLAG); val path = Path(); val rect = RectF(); val corner = RectF(); val keep = RectF() }

    /** Draws [template] and returns true, or returns false when it is not a Nexo template. */
    fun draw(canvas: Canvas, template: String, w: Float, h: Float, paper: String): Boolean {
        val (body, header, colour) = NexoPaper.parts(template) ?: return false
        val tools = local.get()!!
        val paint = tools.paint.apply { reset(); isAntiAlias = true }
        val paperArgb = PagePaper.argb(paper)
        val tinted = colour.id != NexoPaper.WHITE
        val u = min(w, h) / 100f
        val line = max(1f, .22f * u)
        val outline = PagePaper.legible(paper, blend(colour.strong, Color.WHITE, if (tinted) .35f else .25f), 1.6f)
        // Coloured margin: the whole page, then the paper shows again inside the boxes and the writing area.
        if (tinted) canvas.drawColor(colour.margin)
        val side = 7 * u; val top = 6 * u; val bottom = 7 * u
        val headH = 11 * u; val gap = 3 * u; val r = 2 * u
        val inner = w - side * 2
        val dateW = inner * .3f
        val titleW = inner - dateW - gap
        fun box(x: Float, y: Float, bw: Float, bh: Float) {
            tools.rect.set(x, y, x + bw, y + bh)
            paint.style = Paint.Style.FILL; paint.color = paperArgb; canvas.drawRoundRect(tools.rect, r, r, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = line; paint.color = outline; canvas.drawRoundRect(tools.rect, r, r, paint)
        }
        fun dateBox(x: Float, y: Float) {
            box(x, y, dateW, headH)
            // The date's two slashes: day / month / year.
            paint.style = Paint.Style.STROKE; paint.strokeWidth = line * 1.2f; paint.strokeCap = Paint.Cap.ROUND
            paint.color = PagePaper.legible(paper, blend(colour.strong, Color.WHITE, .35f), 1.8f)
            for (at in floatArrayOf(.34f, .6f)) {
                val sx = x + dateW * at
                canvas.drawLine(sx + headH * .12f, y + headH * .28f, sx - headH * .12f, y + headH * .72f, paint)
            }
            paint.strokeCap = Paint.Cap.BUTT
        }
        val titled = header == NexoPaper.TITLE
        if (titled) {
            box(side, top, titleW, headH)
            dateBox(side + titleW + gap, top)
            // The one touch of colour on a white page: a short bar opening the title box.
            paint.style = Paint.Style.FILL; paint.color = PagePaper.legible(paper, colour.strong, 2.5f)
            tools.rect.set(side + 2.2f * u, top + headH * .3f, side + 3f * u, top + headH * .7f)
            canvas.drawRoundRect(tools.rect, .4f * u, .4f * u, paint)
        }
        // Writing area: below the header, or the whole page inside the margin when there is no title row.
        val ax = side; val ay = if (titled) top + headH + gap else top; val aw = inner; val ah = h - ay - bottom
        if (ah <= 0f) return true
        box(ax, ay, aw, ah)
        // The date header: the date box sits in the area's top corner, and the ruling leaves room around it.
        val corner = if (header == NexoPaper.DATE) tools.corner.apply { set(ax + aw - dateW - 2.5f * u, ay + 2.5f * u, ax + aw - 2.5f * u, ay + 2.5f * u + headH) } else null
        val rule = PagePaper.legible(paper, if (tinted) blend(colour.strong, Color.WHITE, .62f) else Color.rgb(201, 205, 203), 1.25f)
        paint.style = Paint.Style.STROKE; paint.color = rule; paint.strokeWidth = max(.75f, .14f * u)
        canvas.save()
        tools.path.rewind(); tools.rect.set(ax, ay, ax + aw, ay + ah); tools.path.addRoundRect(tools.rect, r, r, Path.Direction.CW)
        canvas.clipPath(tools.path)
        if (corner != null) {
            val keep = tools.keep.apply { set(corner.left - gap, ay, ax + aw, corner.bottom + gap) }
            if (android.os.Build.VERSION.SDK_INT >= 26) canvas.clipOutRect(keep)
            else @Suppress("DEPRECATION") canvas.clipRect(keep, android.graphics.Region.Op.DIFFERENCE)
        }
        when (body) {
            "lined" -> {
                val step = 4.6f * u; val inset = 3 * u
                var y = ay + step * 1.4f
                while (y < ay + ah - step * .4f) { canvas.drawLine(ax + inset, y, ax + aw - inset, y, paint); y += step }
            }
            "grid", "grid-small" -> {
                val step = (if (body == "grid") 4.6f else 2.6f) * u
                // Centred, so the grid ends evenly on every side.
                val columns = floor(aw / step).toInt(); val rows = floor(ah / step).toInt()
                val ox = ax + (aw - columns * step) / 2; val oy = ay + (ah - rows * step) / 2
                for (i in 0..columns) { val x = ox + i * step; canvas.drawLine(x, oy, x, oy + rows * step, paint) }
                for (j in 0..rows) { val y = oy + j * step; canvas.drawLine(ox, y, ox + columns * step, y, paint) }
            }
        }
        canvas.restore()
        if (corner != null) dateBox(corner.left, corner.top)
        return true
    }

    private fun blend(from: Int, to: Int, amount: Float): Int = Color.rgb(
        (Color.red(from) * (1 - amount) + Color.red(to) * amount).toInt(),
        (Color.green(from) * (1 - amount) + Color.green(to) * amount).toInt(),
        (Color.blue(from) * (1 - amount) + Color.blue(to) * amount).toInt())
}
