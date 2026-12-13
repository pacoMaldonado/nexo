package com.maldolabs.nexo.home

import com.maldolabs.nexo.design.NexoTheme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.nexo_continue
import knotes.shared.generated.resources.nexo_continue_open
import knotes.shared.generated.resources.nexo_continue_reading
import org.jetbrains.compose.resources.stringResource

/** One thing to pick up again: a notebook or canvas (drawn with its cover) or a book (its own cover image). */
class ContinueItem(
    val key: String, val title: String, val detail: String, val progress: Float?,
    val cover: @Composable (Modifier) -> Unit, val onOpen: () -> Unit,
)

private val Ink: androidx.compose.ui.graphics.Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = NexoTheme.colors.onSurface
private val Muted: androidx.compose.ui.graphics.Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = NexoTheme.colors.onSurfaceVariant

/**
 * "Continue": the last notebooks or books opened, on top of the library, larger, with how far along they are. Most of
 * the time the app is opened to go on with one of them. One card on a phone, two side by side from 560 dp.
 */
@Composable
fun ContinueSection(items: List<ContinueItem>, accent: Color, modifier: Modifier = Modifier) {
    if (items.isEmpty()) return
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = maxWidth >= 560.dp
        val shown = items.take(if (wide) 2 else 1)
        Column {
            Text(stringResource(Res.string.nexo_continue), Modifier.padding(bottom = 12.dp), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // The most recent one is the large primary card (Material 3 Expressive); the next one sits beside it, tonal.
                ContinueHero(shown.first(), Modifier.weight(if (shown.size > 1) 1.6f else 1f))
                if (shown.size > 1) ContinueCard(shown[1], accent, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ContinueHero(item: ContinueItem, modifier: Modifier) {
    val c = NexoTheme.colors
    val shape = RoundedCornerShape(28.dp)
    Row(modifier.heightIn(min = 168.dp).clip(shape).background(c.primary)
        .clickable(role = Role.Button, onClick = item.onOpen).semantics(mergeDescendants = true) { contentDescription = "${item.title}, ${item.detail}" }
        .testTag("continue-${item.key}").padding(start = 22.dp, end = 18.dp, top = 18.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(item.title, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = c.onPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(item.detail, Modifier.padding(top = 4.dp), fontSize = 13.sp, color = c.onPrimary.copy(alpha = .85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            item.progress?.let { done ->
                Box(Modifier.padding(top = 12.dp).fillMaxWidth(.85f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.onPrimary.copy(alpha = .25f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(done.coerceIn(0f, 1f)).background(c.primaryContainer))
                }
            }
            Text(stringResource(if (item.key.startsWith("book-")) Res.string.nexo_continue_reading else Res.string.nexo_continue_open), Modifier.padding(top = 14.dp).clip(RoundedCornerShape(20.dp)).background(c.primaryContainer)
                .padding(horizontal = 18.dp, vertical = 10.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.onPrimaryContainer)
        }
        Box(Modifier.padding(start = 12.dp).width(96.dp).aspectRatio(.75f), contentAlignment = Alignment.Center) { item.cover(Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun ContinueCard(item: ContinueItem, accent: Color, modifier: Modifier) {
    val c = NexoTheme.colors
    val shape = RoundedCornerShape(28.dp)
    Column(modifier.heightIn(min = 168.dp).clip(shape).background(c.surfaceContainer)
        .clickable(role = Role.Button, onClick = item.onOpen).semantics(mergeDescendants = true) { contentDescription = "${item.title}, ${item.detail}" }
        .testTag("continue-${item.key}").padding(16.dp)) {
        Box(Modifier.width(56.dp).aspectRatio(.75f), contentAlignment = Alignment.Center) { item.cover(Modifier.fillMaxWidth()) }
        Text(item.title, Modifier.padding(top = 12.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(item.detail, Modifier.padding(top = 2.dp), fontSize = 12.5.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        item.progress?.let { done ->
            Box(Modifier.padding(top = 10.dp).fillMaxWidth(.8f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.outlineVariant)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(done.coerceIn(0f, 1f)).background(accent))
            }
        }
    }
}
