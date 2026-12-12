package com.maldolabs.nexo.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allient.folio.home.LocalHomeStyle
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Minus
import com.composables.icons.lucide.Plus
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Reminder settings: what reminds, the day's hours, how often undated tasks come back, and the system permissions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TaskSettingsScreen(settings: TaskReminderSettings, onChange: (TaskReminderSettings) -> Unit, host: TasksHost, format: TaskFormat, onBack: () -> Unit) {
    val accent = LocalHomeStyle.current.accent
    fun set(next: TaskReminderSettings) = onChange(next.normalized())
    Column(Modifier.fillMaxSize().background(TaskColors.Background).testTag("task-settings")) {
        TopBack(stringResource(Res.string.nexo_tasks_settings), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp).widthIn(max = 720.dp)) {
            Card {
                SwitchRow(stringResource(Res.string.nexo_tasks_set_dated), stringResource(Res.string.nexo_tasks_set_dated_hint), settings.dated, "set-dated") { set(settings.copy(dated = it)) }
                Divider()
                SwitchRow(stringResource(Res.string.nexo_tasks_set_undated), stringResource(Res.string.nexo_tasks_set_undated_hint, settings.undatedEveryHours), settings.undated, "set-undated") { set(settings.copy(undated = it)) }
                if (settings.undated) FlowRow(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 3, 4, 6, 12, 24).forEach { h -> TaskChoice(stringResource(Res.string.nexo_tasks_every_hours, h), settings.undatedEveryHours == h, { set(settings.copy(undatedEveryHours = h)) }, chosenColor = accent) }
                }
                Divider()
                SwitchRow(stringResource(Res.string.nexo_tasks_set_insist), stringResource(Res.string.nexo_tasks_set_insist_hint), settings.insistOverdue, "set-insist") { set(settings.copy(insistOverdue = it)) }
            }
            Section(stringResource(Res.string.nexo_tasks_set_hours))
            Card {
                Text(stringResource(Res.string.nexo_tasks_set_hours_hint, format.time(settings.dayStart), format.time(settings.dayEnd)), Modifier.padding(14.dp), fontSize = 12.5.sp, color = TaskColors.Muted, lineHeight = 17.sp)
                Stepper(stringResource(Res.string.nexo_tasks_set_start), format.time(settings.dayStart), { set(settings.copy(dayStart = settings.dayStart - 60)) }, { set(settings.copy(dayStart = settings.dayStart + 60)) })
                Stepper(stringResource(Res.string.nexo_tasks_set_end), format.time(settings.dayEnd), { set(settings.copy(dayEnd = settings.dayEnd - 60)) }, { set(settings.copy(dayEnd = (settings.dayEnd + 60).coerceAtMost(23 * 60 + 59))) })
                Stepper(stringResource(Res.string.nexo_tasks_set_morning), format.time(settings.morning), { set(settings.copy(morning = settings.morning - 30)) }, { set(settings.copy(morning = settings.morning + 30)) })
            }
            Section(stringResource(Res.string.nexo_tasks_set_plan))
            Card {
                PlanRow(stringResource(Res.string.nexo_tasks_normal), TaskColors.Ink, stringResource(Res.string.nexo_tasks_plan_normal))
                Divider()
                PlanRow(stringResource(Res.string.nexo_tasks_important), TaskColors.Important, stringResource(Res.string.nexo_tasks_plan_important))
                Divider()
                PlanRow(stringResource(Res.string.nexo_tasks_urgent), TaskColors.Urgent, stringResource(Res.string.nexo_tasks_plan_urgent))
            }
            Section(stringResource(Res.string.nexo_tasks_set_permissions))
            Card {
                val blocked = host.notificationsBlocked()
                ActionRow(stringResource(Res.string.nexo_tasks_set_notifications), stringResource(if (blocked) Res.string.nexo_tasks_notifications_off else Res.string.nexo_tasks_set_notifications_on),
                    if (blocked) stringResource(Res.string.nexo_tasks_allow) else null, host.requestNotifications)
                if (host.exactAlarmsBlocked()) { Divider(); ActionRow(stringResource(Res.string.nexo_tasks_set_exact), stringResource(Res.string.nexo_tasks_exact_off), stringResource(Res.string.nexo_tasks_allow), host.allowExactAlarms) }
                host.openChannelSettings?.let { open ->
                    Divider()
                    Text(stringResource(Res.string.nexo_tasks_set_sound), Modifier.padding(start = 14.dp, top = 12.dp), fontSize = 14.sp, color = TaskColors.Ink)
                    Text(stringResource(Res.string.nexo_tasks_set_sound_hint), Modifier.padding(horizontal = 14.dp), fontSize = 12.sp, color = TaskColors.Muted, lineHeight = 17.sp)
                    FlowRow(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskChoice(stringResource(Res.string.nexo_tasks_normal), false, { open("normal") })
                        TaskChoice(stringResource(Res.string.nexo_tasks_important), false, { open("important") })
                        TaskChoice(stringResource(Res.string.nexo_tasks_urgent), false, { open("urgent") })
                        TaskChoice(stringResource(Res.string.nexo_tasks_undated), false, { open("undated") })
                    }
                }
                host.openBackgroundSettings?.let { open ->
                    Divider()
                    ActionRow(stringResource(Res.string.nexo_tasks_set_background), stringResource(Res.string.nexo_tasks_set_background_hint), stringResource(Res.string.nexo_tasks_open), open)
                }
            }
        }
    }
}

@Composable private fun Card(content: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(20.dp))
    .background(com.maldolabs.nexo.design.NexoTheme.colors.surfaceContainerLow)) { content() }
@Composable private fun Divider() = HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = TaskColors.Line)
@Composable private fun Section(text: String) = Text(text, Modifier.padding(start = 4.dp, top = 24.dp), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = com.maldolabs.nexo.design.NexoTheme.colors.primary)

@Composable
private fun SwitchRow(title: String, hint: String, value: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = TaskColors.Ink)
            Text(hint, fontSize = 12.sp, color = TaskColors.Muted, lineHeight = 17.sp)
        }
        Switch(value, onChange, Modifier.padding(start = 10.dp).testTag(tag))
    }
}

@Composable
private fun Stepper(title: String, value: String, minus: () -> Unit, plus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = 14.sp, color = TaskColors.Ink)
        IconButton(onClick = minus) { Icon(Lucide.Minus, "-", tint = TaskColors.Ink) }
        Text(value, Modifier.width(56.dp), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TaskColors.Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        IconButton(onClick = plus) { Icon(Lucide.Plus, "+", tint = TaskColors.Ink) }
    }
}

@Composable
private fun PlanRow(name: String, color: Color, text: String) {
    Column(Modifier.fillMaxWidth().padding(14.dp)) {
        Text(name, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = color)
        Text(text, Modifier.padding(top = 2.dp), fontSize = 12.5.sp, color = TaskColors.Muted, lineHeight = 18.sp)
    }
}

@Composable
private fun ActionRow(title: String, hint: String, action: String?, onAction: () -> Unit) {
    val accent = LocalHomeStyle.current.accent
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = TaskColors.Ink)
            Text(hint, fontSize = 12.sp, color = TaskColors.Muted, lineHeight = 17.sp)
        }
        if (action != null) TextButton(onClick = onAction) { Text(action, color = accent) }
    }
}
