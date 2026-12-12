package com.maldolabs.nexo.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maldolabs.nexo.design.NexoTheme

/** A top-level place of the library: [key] is what the library switches to ("home", "notes", "tasks", "books", "boards", "preferences"). */
class NavDestination(val key: String, val label: String, val icon: ImageVector, val badge: Int = 0)

/**
 * Material 3 navigation rail for tablets: the menu button (opens the full menu with folders, recent, favourites, Trash
 * and About), the main destinations, and settings at the foot.
 */
@Composable
fun HomeRail(destinations: List<NavDestination>, footer: List<NavDestination>, selected: String?, menuLabel: String, menuIcon: ImageVector,
             onMenu: () -> Unit, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = NexoTheme.colors
    Column(modifier.width(88.dp).fillMaxHeight().background(c.surfaceContainerLow).padding(vertical = 12.dp).testTag("home-rail"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onMenu).semantics { contentDescription = menuLabel; role = Role.Button }
            .testTag("rail-menu"), contentAlignment = Alignment.Center) {
            Icon(menuIcon, null, Modifier.size(24.dp), tint = c.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        destinations.forEach { RailItem(it, selected == it.key) { onSelect(it.key) } }
        Spacer(Modifier.weight(1f))
        footer.forEach { RailItem(it, selected == it.key) { onSelect(it.key) } }
    }
}

@Composable
private fun RailItem(destination: NavDestination, chosen: Boolean, onClick: () -> Unit) {
    val c = NexoTheme.colors
    Column(Modifier.width(80.dp).heightIn(min = 64.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)
        .semantics { selected = chosen; role = Role.Tab }.testTag("nav-${destination.key}").padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Indicator(destination, chosen)
        Text(destination.label, Modifier.padding(top = 4.dp).widthIn(max = 76.dp), fontSize = 12.sp, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium,
            color = if (chosen) c.onSurface else c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Indicator(destination: NavDestination, chosen: Boolean) {
    val c = NexoTheme.colors
    Box {
        Box(Modifier.width(56.dp).height(32.dp).clip(CircleShape).background(if (chosen) c.secondaryContainer else c.surfaceContainerLow.copy(alpha = 0f)),
            contentAlignment = Alignment.Center) {
            Icon(destination.icon, null, Modifier.size(22.dp), tint = if (chosen) c.onSecondaryContainer else c.onSurfaceVariant)
        }
        if (destination.badge > 0) Text(if (destination.badge > 99) "99+" else "${destination.badge}",
            Modifier.align(Alignment.TopEnd).padding(end = 8.dp).heightIn(min = 16.dp).widthIn(min = 16.dp).clip(CircleShape).background(c.error).padding(horizontal = 4.dp),
            fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = c.onError, maxLines = 1)
    }
}

/** Material 3 navigation bar for phones, with the same destinations as the rail. */
@Composable
fun HomeBottomBar(destinations: List<NavDestination>, selected: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = NexoTheme.colors
    Row(modifier.fillMaxWidth().height(80.dp).background(c.surfaceContainer).testTag("home-bottom-bar"), verticalAlignment = Alignment.CenterVertically) {
        destinations.forEach { d ->
            val chosen = selected == d.key
            Column(Modifier.weight(1f).fillMaxHeight().clickable { onSelect(d.key) }.semantics { this.selected = chosen; role = Role.Tab }.testTag("nav-${d.key}"),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Indicator(d, chosen)
                Text(d.label, Modifier.padding(top = 4.dp), fontSize = 12.sp, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (chosen) c.onSurface else c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
