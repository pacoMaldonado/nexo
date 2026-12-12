package com.maldolabs.nexo.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allient.folio.home.LocalHomeStyle
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Picks a deadline: quick days, a calendar, and an optional time. [onDone] gets null for "no deadline". */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun DueDialog(dueAt: Long?, hasTime: Boolean, host: TasksHost, format: TaskFormat, onDismiss: () -> Unit, onDone: (Long?, Boolean) -> Unit) {
    val clock = format.clock
    val now = host.now()
    val today = clock.day(now)
    var epochDay by rememberSaveable { mutableStateOf((dueAt?.let(clock::day) ?: today.plusDays(1)).epochDay) }
    var timed by rememberSaveable { mutableStateOf(dueAt == null || hasTime) }
    var minute by rememberSaveable { mutableIntStateOf(dueAt?.takeIf { hasTime }?.let(clock::minuteOfDay) ?: (12 * 60)) }
    var calendar by rememberSaveable { mutableStateOf(false) }
    var clockPicker by rememberSaveable { mutableStateOf(false) }
    val day = LocalDay.fromEpochDay(epochDay)
    val accent = LocalHomeStyle.current.accent
    // "This week" is Friday of this week (the next one once it is Friday or later).
    val friday = today.plusDays(((4 - today.weekday) + 7) % 7).let { if (it == today) today.plusDays(7) else it }
    AlertDialog(onDismissRequest = onDismiss, modifier = Modifier.testTag("due-dialog"), title = { Text(stringResource(Res.string.nexo_tasks_pick_due)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TaskChoice(stringResource(Res.string.nexo_tasks_today), day == today, { epochDay = today.epochDay }, chosenColor = accent, tag = "due-today")
                TaskChoice(stringResource(Res.string.nexo_tasks_tomorrow), day == today.plusDays(1), { epochDay = today.plusDays(1).epochDay }, chosenColor = accent, tag = "due-tomorrow")
                TaskChoice(stringResource(Res.string.nexo_tasks_this_week), day == friday, { epochDay = friday.epochDay }, chosenColor = accent)
                TaskChoice(stringResource(Res.string.nexo_tasks_in_week), day == today.plusDays(7), { epochDay = today.plusDays(7).epochDay }, chosenColor = accent)
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.nexo_tasks_date), fontSize = 12.sp, color = TaskColors.Muted)
                    Text(format.day(day, now), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = TaskColors.Ink)
                }
                TextButton(onClick = { calendar = true }, Modifier.testTag("due-calendar")) { Text(stringResource(Res.string.nexo_tasks_pick_date), color = accent) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.nexo_tasks_with_time), Modifier.weight(1f), fontSize = 14.sp, color = TaskColors.Ink)
                Switch(timed, { timed = it }, Modifier.testTag("due-timed"))
            }
            if (timed) Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.nexo_tasks_time), fontSize = 12.sp, color = TaskColors.Muted)
                    Text(format.time(minute), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = TaskColors.Ink)
                }
                TextButton(onClick = { clockPicker = true }, Modifier.testTag("due-clock")) { Text(stringResource(Res.string.nexo_tasks_change), color = accent) }
            }
            FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (timed) listOf(9 * 60, 12 * 60, 16 * 60, 18 * 60).forEach { m -> TaskChoice(format.time(m), minute == m, { minute = m }, chosenColor = accent) }
            }
        }
    }, confirmButton = {
        TextButton(onClick = { onDone(clock.at(day, if (timed) minute else 23 * 60 + 59), timed) }, Modifier.testTag("due-done")) { Text(stringResource(Res.string.nexo_tasks_done_button), color = accent) }
    }, dismissButton = {
        Row {
            TextButton(onClick = { onDone(null, true) }, Modifier.testTag("due-clear")) { Text(stringResource(Res.string.nexo_tasks_clear), color = TaskColors.Muted) }
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.nexo_tasks_cancel), color = TaskColors.Muted) }
        }
    })
    if (calendar) {
        // The Material date picker works in UTC midnights.
        val state = rememberDatePickerState(initialSelectedDateMillis = epochDay * LocalClock.DAY)
        DatePickerDialog(onDismissRequest = { calendar = false }, confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let { epochDay = it / LocalClock.DAY }; calendar = false }) { Text(stringResource(Res.string.nexo_tasks_done_button)) }
        }, dismissButton = { TextButton(onClick = { calendar = false }) { Text(stringResource(Res.string.nexo_tasks_cancel)) } }) { DatePicker(state) }
    }
    if (clockPicker) {
        val state = rememberTimePickerState(minute / 60, minute % 60, is24Hour = true)
        AlertDialog(onDismissRequest = { clockPicker = false }, text = { TimePicker(state) }, confirmButton = {
            TextButton(onClick = { minute = state.hour * 60 + state.minute; clockPicker = false }) { Text(stringResource(Res.string.nexo_tasks_done_button)) }
        }, dismissButton = { TextButton(onClick = { clockPicker = false }) { Text(stringResource(Res.string.nexo_tasks_cancel)) } })
    }
}
