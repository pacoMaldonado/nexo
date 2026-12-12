package com.maldolabs.nexo.tasks

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset

/**
 * The small "Task" labels drawn next to handwriting that became a task. They are drawn over the page by the canvas
 * (never saved into the note) at a constant size on screen, and a tap on one opens its task. Tapping a label never
 * writes: the canvas hands the touch here first.
 */
internal class TaskMarks(private val marks: List<Mark>, private val label: String, private val doneLabel: String, private val onOpen: (String) -> Unit) {
    data class Mark(val taskId: String, val done: Boolean, val x: Float, val y: Float, val width: Float, val height: Float)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var pressed: String? = null
    private var downAt = Offset.Zero

    val isEmpty get() = marks.isEmpty()

    /** In page pixels ([width] × [height]), with the canvas already zoomed by [zoom]. */
    private fun place(mark: Mark, width: Float, height: Float, zoom: Float, density: Float, out: RectF) {
        val d = density / zoom
        text.textSize = 11.5f * d
        val w = 18f * d + text.measureText(if (mark.done) doneLabel else label) + 10f * d
        val h = 22f * d
        var left = (mark.x + mark.width) * width + 6f * d
        if (left + w > width) left = (mark.x * width - w - 6f * d).coerceAtLeast(0f)
        val top = ((mark.y + mark.height / 2f) * height - h / 2f).coerceIn(0f, (height - h).coerceAtLeast(0f))
        out.set(left, top, left + w, top + h)
    }

    fun draw(canvas: Canvas, width: Float, height: Float, zoom: Float, density: Float, accent: Int) {
        val d = density / zoom
        for (mark in marks) {
            place(mark, width, height, zoom, density, rect)
            fill.color = if (mark.done) accent else (accent and 0x00FFFFFF) or (0x2E shl 24)
            canvas.drawRoundRect(rect, rect.height() / 2, rect.height() / 2, fill)
            val cx = rect.left + 11f * d; val cy = rect.centerY()
            stroke.strokeWidth = 1.6f * d; stroke.color = if (mark.done) Color.WHITE else accent
            canvas.drawCircle(cx, cy, 5.5f * d, stroke)
            if (mark.done) {
                stroke.strokeWidth = 1.6f * d
                canvas.drawLine(cx - 2.6f * d, cy, cx - .6f * d, cy + 2.2f * d, stroke)
                canvas.drawLine(cx - .6f * d, cy + 2.2f * d, cx + 3f * d, cy - 2.4f * d, stroke)
            }
            text.color = if (mark.done) Color.WHITE else accent
            text.isFakeBoldText = true
            canvas.drawText(if (mark.done) doneLabel else label, rect.left + 19f * d, cy + 4f * d, text)
        }
    }

    /**
     * Takes a touch that starts on a label and keeps the rest of that gesture; true when it was taken.
     * [toPage] maps view coordinates to page fractions.
     */
    fun touch(event: MotionEvent, toPage: (Float, Float) -> Offset, width: Float, height: Float, zoom: Float, density: Float, slop: Float): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val p = toPage(event.x, event.y)
                pressed = marks.firstOrNull { m -> place(m, width, height, zoom, density, rect); rect.inset(-6f * density / zoom, -6f * density / zoom); rect.contains(p.x * width, p.y * height) }?.taskId
                downAt = Offset(event.x, event.y)
                return pressed != null
            }
            MotionEvent.ACTION_MOVE -> if (pressed != null) { if ((Offset(event.x, event.y) - downAt).getDistance() > slop * 2) pressed = "" ; return true }
            MotionEvent.ACTION_UP -> pressed?.let { id -> pressed = null; if (id.isNotEmpty()) onOpen(id); return true }
            MotionEvent.ACTION_CANCEL -> if (pressed != null) { pressed = null; return true }
            else -> if (pressed != null) return true
        }
        return false
    }

    companion object {
        fun slop(context: android.content.Context) = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    }
}

/** The labels of one notebook's tasks, by page id. */
@androidx.compose.runtime.Composable
internal fun rememberTaskMarks(store: NexoTasks, notebookId: String, onOpen: (String) -> Unit): Map<String, TaskMarks> {
    val tasks by store.tasks.collectAsState()
    val label = androidx.compose.ui.res.stringResource(com.allient.folio.R.string.nexo_tasks_mark)
    val done = androidx.compose.ui.res.stringResource(com.allient.folio.R.string.nexo_tasks_mark_done)
    val open by androidx.compose.runtime.rememberUpdatedState(onOpen)
    return androidx.compose.runtime.remember(tasks, notebookId, label, done) {
        tasks.mapNotNull { task -> task.origin?.takeIf { it.notebookId == notebookId && it.width > 0f }?.let { task to it } }
            .groupBy({ it.second.pageId }) { (task, o) -> TaskMarks.Mark(task.id, task.done, o.x, o.y, o.width, o.height) }
            .mapValues { (_, marks) -> TaskMarks(marks, label, done) { open(it) } }
    }
}
