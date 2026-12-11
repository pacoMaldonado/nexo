package com.maldolabs.nexo.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

private val ShadowInk = Color(0xFF1E2B28)
private val PageEdge = Color(0xFFFBFAF7)
private val PageEdgeLine = Color(0xFFE6E2DA)
private val Ribbon = Color(0xFFB23A3A)
private val Metal = listOf(Color(0xFF7E8383), Color(0xFFF4F5F3), Color(0xFFB4B8B6), Color(0xFF5F6463))

/** Room the spiral takes outside the cover, which the caller leaves free on that side. */
val SpiralOverhang: Dp = 8.dp

/**
 * A notebook (spiral on the left, pages showing at the edge) or an infinite canvas (a landscape pad, spiral on top) drawn
 * as an object resting on the desk: soft contact shadow, [style]'s colour and material, a red ribbon when [favorite].
 * It fills the width it is given; a notebook is 3:4 and a canvas sits at the bottom of the same 3:4 space.
 * Nothing is clipped: the rings stand out of the cover by [SpiralOverhang].
 */
@Composable
fun NotebookObject(style: CoverStyle, canvas: Boolean, favorite: Boolean, modifier: Modifier = Modifier,
                   /** The notebook's own picture, drawn over the cover colour; the sheen still lies on top. */
                   photo: (@Composable (Modifier) -> Unit)? = null) {
    // A canvas sits low in the space, resting on the shelf like the notebooks: resting on the shelf without leaving a hole above it.
    BoxWithConstraints(modifier.aspectRatio(.75f), contentAlignment = if (canvas) BiasAlignment(0f, .8f) else Alignment.BottomCenter) {
        // Sizes follow the object: a list thumbnail gets smaller rings than a grid tile.
        val scale = (maxWidth / 150.dp).coerceIn(.35f, 1.3f)
        val corner = 9.dp * scale
        val bound = 3.dp * scale
        val shape = if (canvas) RoundedCornerShape(corner) else RoundedCornerShape(bound, corner, corner, bound)
        val edge = (3.dp * scale).coerceAtLeast(1.5.dp)
        val ring = SpiralOverhang * scale
        Box(Modifier.fillMaxWidth().aspectRatio(if (canvas) 1.25f else .75f)
            .padding(start = if (canvas) 0.dp else ring, top = if (canvas) ring else 0.dp, end = edge, bottom = edge)) {
            // The block of pages under the cover, showing at the free edges.
            Box(Modifier.matchParentSize().offset(edge, edge)
                .shadow(2.dp * scale, shape, ambientColor = ShadowInk, spotColor = ShadowInk)
                .background(PageEdge, shape).drawWithCache {
                    val step = max(2f, 2.dp.toPx() * scale)
                    onDrawBehind {
                        var y = step
                        while (y < size.height) { drawLine(PageEdgeLine, Offset(0f, y), Offset(size.width, y), 1f); y += step }
                    }
                })
            // Platform elevation shadows: drawn by the renderer outside the object's bounds, so no parent clips them
            // (Modifier.dropShadow was cut off at the tile's edge).
            Box(Modifier.matchParentSize().shadow(11.dp * scale, shape, ambientColor = ShadowInk, spotColor = ShadowInk).clip(shape)
                .background(style.color).drawWithCache {
                    val texture = material(style, this.size, density)
                    val sheen = Brush.linearGradient(
                        0f to Color.White.copy(alpha = .16f), .4f to Color.Transparent, 1f to Color.Black.copy(alpha = .08f),
                        start = Offset.Zero, end = Offset(size.width, size.height * .9f))
                    onDrawWithContent { if (photo == null) texture(); drawContent(); drawRect(sheen) }
                }) { photo?.invoke(Modifier.matchParentSize()) }
            if (favorite) Canvas(Modifier.matchParentSize()) { drawRibbon(scale) }
            Canvas(Modifier.matchParentSize()) { drawSpiral(canvas, scale) }
        }
    }
}

/** The material's texture over the cover colour. Grain uses a fixed seed, so a cover looks the same every time. */
private fun material(style: CoverStyle, size: Size, density: Float): DrawScope.() -> Unit = when (style.material) {
    CoverMaterial.Plain -> ({})
    CoverMaterial.Kraft, CoverMaterial.Leather -> {
        val random = Random(style.id.hashCode())
        val count = (size.width * size.height / (density * density * 9f)).roundToInt().coerceAtMost(4000)
        val dots = List(count) { Offset(random.nextFloat() * size.width, random.nextFloat() * size.height) to random.nextFloat() }
        val leather = style.material == CoverMaterial.Leather
        ({
            val radius = density * .6f
            dots.forEach { (at, tone) ->
                drawCircle(if (tone > .5f) Color.Black.copy(alpha = .10f) else Color.White.copy(alpha = if (leather) .05f else .08f), radius, at)
            }
            if (leather) {
                // The elastic band that keeps the notebook shut.
                val x = size.width * .84f
                val band = density * 3.5f
                drawRect(Brush.horizontalGradient(listOf(Color(0xFF0E0E0E), Color(0xFF3A3A3A), Color(0xFF0E0E0E)), x, x + band),
                    Offset(x, 0f), Size(band, size.height))
            }
        })
    }
    CoverMaterial.Linen -> ({
        val step = density * 2.5f
        val thread = Color.Black.copy(alpha = .12f)
        var y = 0f
        while (y < size.height) { drawLine(thread, Offset(0f, y), Offset(size.width, y), density * .5f); y += step }
        var x = 0f
        while (x < size.width) { drawLine(thread, Offset(x, 0f), Offset(x, size.height), density * .5f); x += step }
    })
}

/** One metal ring through a punched hole, along the left edge (notebook) or the top edge (canvas). */
private fun DrawScope.drawSpiral(top: Boolean, scale: Float) {
    val unit = 1.dp.toPx() * scale
    val length = if (top) size.width else size.height
    val margin = length * (if (top) .05f else .04f)
    val span = length - margin * 2
    val count = max(4, (span / (15f * unit)).roundToInt())
    val step = span / count
    val metal = if (top) Brush.verticalGradient(Metal, -9f * unit, 6f * unit) else Brush.horizontalGradient(Metal, -9f * unit, 6f * unit)
    val shade = Color.Black.copy(alpha = .25f)
    val hole = Color.Black.copy(alpha = .6f)
    repeat(count) { i ->
        val c = margin + step * (i + .5f)
        // In "along, across" terms: the hole sits 6 units inside the cover and the ring loops 9 units out of it.
        fun at(along: Float, across: Float) = if (top) Offset(c + along * unit, across * unit) else Offset(across * unit, c + along * unit)
        val path = Path().apply {
            val start = at(-3f, 6.5f); moveTo(start.x, start.y)
            val a = at(-3.5f, -8.5f); val b = at(3.5f, -8.5f); val end = at(2.6f, 3f)
            cubicTo(a.x, a.y, b.x, b.y, end.x, end.y)
        }
        val holeCentre = at(0f, 6f)
        drawOval(hole, Offset(holeCentre.x - 2.5f * unit, holeCentre.y - 2.5f * unit), Size(5f * unit, 5f * unit))
        translate(.9f * unit, .9f * unit) { drawPath(path, shade, style = Stroke(3.6f * unit, cap = StrokeCap.Round)) }
        drawPath(path, metal, style = Stroke(3f * unit, cap = StrokeCap.Round))
    }
}

/** The favourite mark: a cloth bookmark hanging from the top edge, with a notched end. */
private fun DrawScope.drawRibbon(scale: Float) {
    val width = 11.dp.toPx() * scale
    val left = size.width * .8f - width
    val top = -3.dp.toPx() * scale
    val bottom = size.height * .32f
    val ribbon = Path().apply {
        moveTo(left, top); lineTo(left + width, top); lineTo(left + width, bottom)
        lineTo(left + width / 2, bottom - width * .55f); lineTo(left, bottom); close()
    }
    translate(1.dp.toPx(), 1.5.dp.toPx()) { drawPath(ribbon, Color.Black.copy(alpha = .2f)) }
    drawPath(ribbon, Ribbon)
}
