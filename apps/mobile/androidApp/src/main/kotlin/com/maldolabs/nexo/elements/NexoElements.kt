package com.maldolabs.nexo.elements

import android.content.Context
import com.allient.folio.InkPoint
import com.allient.folio.InkStroke
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** One line of an element: points in the element's own box (0..1 across, 0..1 down) and how it is drawn. */
internal class ElementLine(
    val points: List<Pair<Float, Float>>, val width: Float = 1f, val dashed: Boolean = false,
    val brush: String = "Fineliner", val engine: String = SHAPE, val color: Int? = null,
    val lineStyle: String? = null, val filled: Boolean = false, val fillColor: Int? = null,
    /** Pressure of each point for ink kept from a page; shapes are drawn as one edge (1). */
    val pressures: List<Float>? = null,
) { companion object { const val SHAPE = "shape-v1" } }

/**
 * A reusable element: lines in a box of [aspect] (height / width on screen) that takes [width] of the page across when
 * placed. Placed elements are ordinary strokes on the active layer, so the lasso moves, resizes, copies and pastes them.
 */
internal class NexoElement(val id: String, val name: String, val aspect: Float, val width: Float, val lines: List<ElementLine>, val own: Boolean = false) {
    /**
     * The strokes of this element in page fractions inside [box] (left, top, right, bottom). Shapes take [colour]; ink
     * saved from a page keeps its own colour. [unit] scales line widths (document units per element width unit).
     */
    fun strokes(box: android.graphics.RectF, colour: Int, unit: Float, layer: String): List<InkStroke> = lines.map { line ->
        InkStroke(line.brush, line.color ?: colour, line.width * unit, line.points.mapIndexed { i, (x, y) ->
            InkPoint(box.left + x * box.width(), box.top + y * box.height(), line.pressures?.getOrNull(i) ?: 1f)
        }, id = UUID.randomUUID().toString(), layerId = layer, engine = line.engine,
            lineStyle = line.lineStyle ?: if (line.dashed) "dashed" else "solid", filled = line.filled, fillColor = line.fillColor)
    }
}

/** The elements Nexo comes with, drawn as shapes so they can be resized without blurring. */
internal object NexoElements {
    private fun rect(l: Float, t: Float, r: Float, b: Float) = listOf(l to t, r to t, r to b, l to b, l to t)
    private fun box(l: Float, t: Float, r: Float, b: Float, width: Float = 1f, dashed: Boolean = false) = ElementLine(rect(l, t, r, b), width, dashed)
    private fun hline(x1: Float, x2: Float, y: Float, width: Float = 1f) = ElementLine(listOf(x1 to y, x2 to y), width)
    private fun circle(cx: Float, cy: Float, rx: Float, ry: Float, width: Float) =
        ElementLine((0..48).map { i -> val a = 2 * PI * i / 48; (cx + rx * cos(a)).toFloat() to (cy + ry * sin(a)).toFloat() }, width)

    /** [rows] boxes to tick, each followed by a line to write on, in a box [aspect] tall. */
    private fun checklist(rows: Int, aspect: Float): List<ElementLine> = (0 until rows).flatMap { i ->
        val rowH = 1f / rows
        val top = i * rowH + rowH * .22f
        val side = rowH * .56f
        val sideX = side * aspect // a square on screen
        listOf(box(0f, top, sideX, top + side, .9f), hline(sideX + .04f, 1f, top + side, .7f))
    }

    val builtIn: List<NexoElement> = listOf(
        NexoElement("attendees", "attendees", aspect = 1f, width = .55f, lines = checklist(10, 1f)),
        NexoElement("date-time", "date-time", aspect = .16f, width = .45f, lines = listOf(
            box(0f, 0f, .6f, 1f), ElementLine(listOf(.26f to .25f, .21f to .75f)), ElementLine(listOf(.41f to .25f, .36f to .75f)),
            box(.66f, 0f, 1f, 1f))),
        NexoElement("box", "box", aspect = .55f, width = .7f, lines = listOf(box(0f, 0f, 1f, 1f, dashed = true))),
        NexoElement("title-line", "title-line", aspect = .12f, width = .8f, lines = listOf(hline(0f, 1f, .3f, 2.2f), hline(0f, .55f, .9f, .8f))),
        NexoElement("number", "number", aspect = 1f, width = .2f, lines = listOf(circle(.5f, .5f, .48f, .48f, 1.6f))),
        NexoElement("tasks", "tasks", aspect = .55f, width = .6f, lines = checklist(5, .55f)),
    )
}

/**
 * The user's own elements, one JSON file each in `files/nexo-elements`. Points are kept in the element's box, so an
 * element fits any page shape. Not part of backups yet, like the own templates.
 */
internal class ElementLibrary(context: Context) {
    private val folder = File(context.filesDir, "nexo-elements")

    fun all(): List<NexoElement> = folder.listFiles { f -> f.extension == "json" }.orEmpty().sortedByDescending { it.lastModified() }.mapNotNull { file ->
        runCatching { read(file.nameWithoutExtension, JSONObject(file.readText())) }.getOrNull()
    }

    fun delete(id: String) { File(folder, "$id.json").takeIf { it.parentFile == folder }?.delete() }

    /**
     * Saves [strokes] (page fractions on a page [pageW] x [pageH] px) as an element called [name]. With [shapesOnly] only
     * the shapes are kept, so a filled-in list saves as an empty one. Returns false when nothing was left to save.
     */
    fun save(name: String, strokes: List<InkStroke>, pageW: Float, pageH: Float, shapesOnly: Boolean): Boolean {
        val kept = strokes.filter { it.points.isNotEmpty() && (!shapesOnly || it.engine == ElementLine.SHAPE) }
        if (kept.isEmpty()) return false
        val points = kept.flatMap { it.points }
        val left = points.minOf { it.x }; val right = points.maxOf { it.x }
        val top = points.minOf { it.y }; val bottom = points.maxOf { it.y }
        val w = (right - left).coerceAtLeast(.001f); val h = (bottom - top).coerceAtLeast(.001f)
        val json = JSONObject().put("name", name.trim().take(40)).put("aspect", (h * pageH / (w * pageW)).toDouble()).put("width", w.toDouble())
            .put("lines", JSONArray().apply { kept.forEach { s -> put(JSONObject()
                .put("brush", s.brush).put("engine", s.engine).put("color", s.color).put("width", (s.width / w).toDouble()).put("lineStyle", s.lineStyle)
                .put("filled", s.filled).apply { s.fillColor?.let { put("fillColor", it) } }
                .put("points", JSONArray().apply { s.points.forEach { p -> put(((p.x - left) / w).toDouble()); put(((p.y - top) / h).toDouble()); put(p.pressure.toDouble()) } })) } })
        folder.mkdirs()
        val id = UUID.randomUUID().toString()
        val target = File(folder, "$id.json"); val partial = File(folder, "$id.part")
        partial.writeText(json.toString())
        return partial.renameTo(target)
    }

    private fun read(id: String, json: JSONObject): NexoElement {
        val lines = json.getJSONArray("lines").let { array -> (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val raw = o.getJSONArray("points")
            val pts = (0 until raw.length() / 3).map { k -> raw.getDouble(k * 3).toFloat() to raw.getDouble(k * 3 + 1).toFloat() }
            val pressures = (0 until raw.length() / 3).map { k -> raw.getDouble(k * 3 + 2).toFloat() }
            ElementLine(pts, o.getDouble("width").toFloat(), brush = o.getString("brush"), engine = o.getString("engine"), color = o.getInt("color"),
                lineStyle = o.optString("lineStyle", "solid"), filled = o.optBoolean("filled"), fillColor = if (o.has("fillColor")) o.getInt("fillColor") else null,
                pressures = pressures)
        } }
        return NexoElement(id, json.getString("name"), json.getDouble("aspect").toFloat(), json.getDouble("width").toFloat(), lines, own = true)
    }
}
