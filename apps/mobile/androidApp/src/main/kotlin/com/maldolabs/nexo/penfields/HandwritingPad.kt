package com.maldolabs.nexo.penfields

import com.maldolabs.nexo.design.NexoTheme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allient.folio.HandwritingRecognizer
import com.allient.folio.InkPoint
import com.allient.folio.InkStroke
import com.allient.folio.LucideGlyph
import com.allient.folio.R
import com.composables.icons.lucide.CornerDownLeft
import com.composables.icons.lucide.Delete
import com.composables.icons.lucide.GripHorizontal
import com.composables.icons.lucide.Keyboard
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Space
import com.composables.icons.lucide.X
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val Card: androidx.compose.ui.graphics.Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = NexoTheme.colors.surfaceContainerLow
private val Paper = Color.White
private val Ink: androidx.compose.ui.graphics.Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = NexoTheme.colors.onSurface
private val Muted: androidx.compose.ui.graphics.Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = NexoTheme.colors.onSurfaceVariant
private val Line: androidx.compose.ui.graphics.Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = NexoTheme.colors.outlineVariant
private val Sage: androidx.compose.ui.graphics.Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = NexoTheme.colors.primary
private val SageSoft: androidx.compose.ui.graphics.Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = NexoTheme.colors.primaryContainer

/** Pen rest before a line is read: long enough to dot an i, short enough to feel immediate. */
private const val READ_AFTER_MS = 650L

/** A stroke on the pad, in pad pixels, with the time of each point since the stroke began. */
private class PadStroke(val points: MutableList<Offset> = mutableListOf(), val times: MutableList<Long> = mutableListOf(), val start: Long)

/**
 * The writing pad shown instead of the keyboard after a pen tap on a text field: a strip to write in, read a moment
 * after the pen rests and typed into the field; the other readings stay as chips that replace it with one tap;
 * Delete, Space and the field's Enter action on the side; a grip to move it, Keyboard and Close on top.
 */
@Composable
internal fun HandwritingPad(session: PenFieldInput.PadSession) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strokes = remember { mutableStateListOf<PadStroke>() }
    var live by remember { mutableStateOf<PadStroke?>(null) }
    var redraw by remember { mutableIntStateOf(0) }
    var written by remember { mutableIntStateOf(0) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var reading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var typed by remember { mutableStateOf("") }
    var others by remember { mutableStateOf<List<String>>(emptyList()) }
    var penSeen by remember { mutableStateOf(false) }
    val failedText = stringResource(R.string.nexo_pad_failed)
    val downloadingText = stringResource(R.string.nexo_pad_downloading)

    // Reads what is on the pad once the pen has rested; a new stroke restarts the wait.
    LaunchedEffect(written) {
        if (written == 0 || strokes.isEmpty()) return@LaunchedEffect
        delay(READ_AFTER_MS)
        if (live != null || size.width <= 0 || size.height <= 0) return@LaunchedEffect
        val w = size.width.toFloat(); val h = size.height.toFloat()
        val read = strokes.toList()
        val ink = read.map { stroke ->
            InkStroke("Pen", 0, 2f, stroke.points.mapIndexed { i, p -> InkPoint(p.x / w, p.y / h, .5f, stroke.times[i]) })
        }
        reading = true
        val language = HandwritingRecognizer.language(context)
        try {
            if (!HandwritingRecognizer.isDownloaded(language)) status = downloadingText
            // The pad is wider than tall: its shape keeps the letters' real proportions for the reader.
            val readings = HandwritingRecognizer.recognizeLines(ink, language, h / w)
            val best = readings.firstOrNull()?.trim().orEmpty()
            if (best.isEmpty()) status = failedText
            else {
                typed = session.type(best)
                others = readings.drop(1).map { it.trim() }.filter { it.isNotEmpty() && it != best }.take(4)
                status = null
                // Only what was read: strokes added while reading wait for the next reading.
                strokes.removeAll(read); redraw++
                if (strokes.isNotEmpty()) written++
            }
        } catch (error: CancellationException) { throw error }
        catch (_: Exception) { status = failedText }
        finally { reading = false }
    }

    Column(Modifier.fillMaxWidth().shadow(14.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Card)
        .border(1.dp, Line, RoundedCornerShape(22.dp)).padding(start = 10.dp, end = 10.dp, bottom = 10.dp).testTag("pen-pad")) {
        // The handle across the top: drag it (pen or finger) to move the pad off whatever it covers; a double tap
        // sends it back to the bottom of the screen.
        val move = Modifier.pointerInput(Unit) {
            detectDragGestures { change, amount -> change.consume(); session.moveBy(amount.x.roundToInt(), amount.y.roundToInt()) }
        }.pointerInput(Unit) { detectTapGestures(onDoubleTap = { session.toBottom() }) }
        val moveLabel = androidx.compose.ui.res.stringResource(R.string.nexo_pad_move)
        Box(Modifier.fillMaxWidth().height(22.dp).then(move).semantics { contentDescription = moveLabel }
            .testTag("pen-pad-handle"), contentAlignment = Alignment.Center) {
            Box(Modifier.width(44.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Line))
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).then(move).semantics { contentDescription = moveLabel }, contentAlignment = Alignment.Center) {
                LucideGlyph(Lucide.GripHorizontal, Modifier.size(22.dp), Muted)
            }
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    reading -> {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Sage)
                        Text(status ?: stringResource(R.string.nexo_pad_reading), fontSize = 13.sp, color = Muted, maxLines = 1)
                    }
                    status != null -> Text(status!!, fontSize = 13.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    others.isNotEmpty() -> others.forEach { other ->
                        // Another reading of what was just typed: one tap swaps it in.
                        Text(other, Modifier.clip(RoundedCornerShape(14.dp)).background(SageSoft).clickable(role = Role.Button) {
                            typed = session.replace(typed, other); others = emptyList()
                        }.padding(horizontal = 12.dp, vertical = 8.dp).testTag("pen-pad-alternative"), fontSize = 14.sp, color = Sage, fontWeight = FontWeight.Medium, maxLines = 1)
                    }
                    else -> Text(stringResource(R.string.nexo_pad_hint), fontSize = 13.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            PadButton(Lucide.Keyboard, stringResource(R.string.nexo_pad_keyboard), "pen-pad-keyboard") { session.toKeyboard() }
            PadButton(Lucide.X, stringResource(R.string.nexo_pad_close), "pen-pad-close") { PenFieldInput.close() }
        }
        Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(Paper).border(1.dp, Line, RoundedCornerShape(16.dp))
                .onSizeChanged { size = it }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            // Once the pen has written here, a resting hand does not.
                            if (change.type == PointerType.Stylus) penSeen = true
                            if (penSeen && change.type == PointerType.Touch) { change.consume(); continue }
                            when (event.type) {
                                PointerEventType.Press -> {
                                    status = null; others = emptyList()
                                    live = PadStroke(start = change.uptimeMillis).also { it.points += change.position; it.times += 0L }
                                    redraw++
                                }
                                PointerEventType.Move -> live?.let { stroke ->
                                    change.historical.forEach { stroke.points += it.position; stroke.times += it.uptimeMillis - stroke.start }
                                    stroke.points += change.position; stroke.times += change.uptimeMillis - stroke.start
                                    redraw++
                                }
                                PointerEventType.Release -> live?.let { stroke ->
                                    strokes += stroke; live = null; written++; redraw++
                                }
                                else -> Unit
                            }
                            change.consume()
                        }
                    }
                }.testTag("pen-pad-surface")) {
                val line = Line; val ink = Ink
                Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
                    redraw.let { }
                    // A writing line two thirds down, dashed so it guides without looking like ruling.
                    val baseline = size.height * .7f
                    drawLine(line, Offset(16.dp.toPx(), baseline), Offset(size.width - 16.dp.toPx(), baseline), 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())))
                    val pen = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    (strokes + listOfNotNull(live)).forEach { stroke ->
                        if (stroke.points.size == 1) drawCircle(ink, 1.6.dp.toPx(), stroke.points[0])
                        else drawPath(Path().apply { moveTo(stroke.points[0].x, stroke.points[0].y); stroke.points.drop(1).forEach { lineTo(it.x, it.y) } }, ink, style = pen)
                    }
                }
                if (strokes.isEmpty() && live == null && !reading) Text(stringResource(R.string.nexo_pad_write_here), Modifier.align(Alignment.Center), fontSize = 15.sp, color = Line)
            }
            Column(Modifier.width(56.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RepeatButton(Lucide.Delete, stringResource(R.string.nexo_pad_delete), Modifier.weight(1f), "pen-pad-delete") {
                    // Clears unread ink first; with nothing on the pad it deletes in the field.
                    if (strokes.isNotEmpty()) { strokes.removeAt(strokes.lastIndex); redraw++ } else { session.backspace(); others = emptyList() }
                }
                SideButton(Lucide.Space, stringResource(R.string.nexo_pad_space), Modifier.weight(1f), "pen-pad-space") { session.space(); others = emptyList() }
                SideButton(Lucide.CornerDownLeft, stringResource(R.string.nexo_pad_enter), Modifier.weight(1f), "pen-pad-enter", filled = true) {
                    scope.launch { session.enter() }; others = emptyList()
                }
            }
        }
    }
}

@Composable
private fun PadButton(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) =
    Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
        .semantics { contentDescription = label }.testTag(tag), contentAlignment = Alignment.Center) {
        LucideGlyph(icon, Modifier.size(22.dp), Ink)
    }

@Composable
private fun SideButton(icon: ImageVector, label: String, modifier: Modifier, tag: String, filled: Boolean = false, onClick: () -> Unit) =
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (filled) Sage else Paper).border(1.dp, if (filled) Sage else Line, RoundedCornerShape(14.dp))
        .clickable(role = Role.Button, onClickLabel = label, onClick = onClick).semantics { contentDescription = label }.testTag(tag), contentAlignment = Alignment.Center) {
        LucideGlyph(icon, Modifier.size(22.dp), if (filled) Color.White else Ink)
    }

/** Delete: one press deletes once; held, it keeps deleting, faster after a moment, like a keyboard's. */
@Composable
private fun RepeatButton(icon: ImageVector, label: String, modifier: Modifier, tag: String, onRepeat: () -> Unit) {
    val scope = rememberCoroutineScope()
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Paper).border(1.dp, Line, RoundedCornerShape(14.dp))
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val down = awaitPointerEvent()
                    if (down.type != PointerEventType.Press) continue
                    down.changes.forEach { it.consume() }
                    onRepeat()
                    val repeat = scope.launch { delay(450); var step = 110L; while (isActive) { onRepeat(); delay(step); step = maxOf(45L, step - 10) } }
                    do { val next = awaitPointerEvent(); next.changes.forEach { it.consume() } } while (next.type != PointerEventType.Release)
                    repeat.cancel()
                }
            }
        }.semantics { contentDescription = label }.testTag(tag), contentAlignment = Alignment.Center) {
        LucideGlyph(icon, Modifier.size(22.dp), Ink)
    }
}
