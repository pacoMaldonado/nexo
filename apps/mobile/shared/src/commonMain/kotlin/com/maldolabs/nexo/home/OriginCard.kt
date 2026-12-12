package com.maldolabs.nexo.home

import com.maldolabs.nexo.design.NexoTheme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.nexo_about_origin_body
import knotes.shared.generated.resources.nexo_about_origin_credit
import knotes.shared.generated.resources.nexo_about_origin_github
import knotes.shared.generated.resources.nexo_about_origin_title
import knotes.shared.generated.resources.nexo_about_origin_web
import org.jetbrains.compose.resources.stringResource

/**
 * About → where Nexo comes from: Folio by Allient, whose code it is built on (Apache License 2.0), what Nexo adds,
 * and links to the original project and its maker. Shown near the top so nobody can miss it.
 */
@Composable
fun OriginCard(accent: Color, soft: Color, corner: androidx.compose.ui.unit.Dp, onOpenGithub: () -> Unit, onOpenAllient: () -> Unit) {
    val shape = RoundedCornerShape(corner)
    Column(Modifier.padding(top = 24.dp).fillMaxWidth().clip(shape).background(Color.White).border(1.dp, soft, shape)
        .padding(18.dp).testTag("about-origin"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.nexo_about_origin_title), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = NexoTheme.colors.onSurface)
        Text(stringResource(Res.string.nexo_about_origin_body), fontSize = 14.sp, lineHeight = 21.sp, color = NexoTheme.colors.onSurface)
        Text(stringResource(Res.string.nexo_about_origin_credit), fontSize = 13.sp, lineHeight = 19.sp, color = NexoTheme.colors.onSurfaceVariant)
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onOpenGithub, Modifier.weight(1f).heightIn(min = 48.dp).testTag("about-origin-github"), shape = RoundedCornerShape(14.dp)) {
                Text(stringResource(Res.string.nexo_about_origin_github), color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(onOpenAllient, Modifier.weight(1f).heightIn(min = 48.dp).testTag("about-origin-allient"), shape = RoundedCornerShape(14.dp)) {
                Text(stringResource(Res.string.nexo_about_origin_web), color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
