package com.maldolabs.nexo.tasks

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.allient.folio.InkStroke
import com.allient.folio.NotebookRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The task's own handwriting: the lassoed strokes drawn once into a small PNG (at most 480 × 200) when the task is
 * captured, so lists never load a notebook to show it. Files live in files/nexo-tasks/ink/<task id>.png.
 */
internal object TaskInk {
    private const val PAGE_WIDTH = 1200f
    private const val MAX_W = 480f
    private const val MAX_H = 200f
    private val cache = LruCache<String, ImageBitmap>(24)

    private fun file(context: Context, id: String) = File(context.filesDir, "nexo-tasks/ink/$id.png")

    /** Bounds of [strokes] in page fractions: left, top, width, height. */
    fun bounds(strokes: List<InkStroke>): FloatArray? {
        val points = strokes.flatMap { it.points }
        if (points.isEmpty()) return null
        val left = points.minOf { it.x }; val top = points.minOf { it.y }
        return floatArrayOf(left, top, points.maxOf { it.x } - left, points.maxOf { it.y } - top)
    }

    suspend fun save(context: Context, id: String, strokes: List<InkStroke>, pageShape: Float) = withContext(Dispatchers.IO) {
        val box = bounds(strokes) ?: return@withContext
        val pageHeight = PAGE_WIDTH * pageShape
        val maxWidth = strokes.maxOf { it.width } * PAGE_WIDTH / 600f
        val pad = 6f + maxWidth
        val left = box[0] * PAGE_WIDTH - pad; val top = box[1] * pageHeight - pad
        val w = box[2] * PAGE_WIDTH + 2 * pad; val h = box[3] * pageHeight + 2 * pad
        val scale = minOf(1f, MAX_W / w, MAX_H / h)
        val bitmap = Bitmap.createBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        try {
            Canvas(bitmap).apply {
                scale(scale, scale); translate(-left, -top)
                com.maldolabs.nexo.pens.Highlighter.drawingOrder(strokes).forEach { NotebookRenderer.drawStroke(this, it, PAGE_WIDTH, pageHeight) }
            }
            val target = file(context, id)
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, "$id.tmp")
            temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (!temp.renameTo(target)) temp.delete()
            cache.remove(id)
        } finally { bitmap.recycle() }
    }

    fun delete(context: Context, id: String) { cache.remove(id); file(context, id).delete() }

    private suspend fun load(context: Context, id: String): ImageBitmap? = cache.get(id) ?: withContext(Dispatchers.IO) {
        val f = file(context, id)
        if (!f.isFile) null else BitmapFactory.decodeFile(f.path)?.asImageBitmap()?.also { cache.put(id, it) }
    }

    @Composable
    fun Preview(id: String, modifier: Modifier) {
        val context = LocalContext.current
        val image by produceState(cache.get(id), id) { if (value == null) value = load(context, id) }
        image?.let { Image(it, null, modifier, contentScale = ContentScale.Fit) }
    }
}
