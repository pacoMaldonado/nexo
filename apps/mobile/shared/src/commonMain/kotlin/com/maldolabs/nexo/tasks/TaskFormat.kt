package com.maldolabs.nexo.tasks

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.nexo_tasks_due_none
import knotes.shared.generated.resources.nexo_tasks_late_days
import knotes.shared.generated.resources.nexo_tasks_late_hours
import knotes.shared.generated.resources.nexo_tasks_late_minutes
import knotes.shared.generated.resources.nexo_tasks_months
import knotes.shared.generated.resources.nexo_tasks_today
import knotes.shared.generated.resources.nexo_tasks_tomorrow
import knotes.shared.generated.resources.nexo_tasks_weekdays
import knotes.shared.generated.resources.nexo_tasks_yesterday
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** Dates as the task screens show them: "Hoy 16:00", "Mañana", "lun 14, 10:00", "30 ene 2028". */
internal class TaskFormat(
    val clock: LocalClock,
    private val weekdays: List<String>, private val months: List<String>,
    private val today: String, private val tomorrow: String, private val yesterday: String, val none: String,
    private val lateMinutes: String, private val lateHours: String, private val lateDays: String,
) {
    fun time(minute: Int) = "${minute / 60}:${(minute % 60).toString().padStart(2, '0')}"
    fun time(utc: Long) = time(clock.minuteOfDay(utc))

    fun day(day: LocalDay, now: Long, withWeekday: Boolean = true): String {
        val current = clock.day(now)
        return when (day.epochDay - current.epochDay) {
            0L -> today; 1L -> tomorrow; -1L -> yesterday
            else -> buildString {
                if (withWeekday && kotlin.math.abs(day.epochDay - current.epochDay) <= 7) append(weekdays.getOrElse(day.weekday) { "" }).append(' ')
                append(day.day).append(' ').append(months.getOrElse(day.month - 1) { "" })
                if (day.year != current.year) append(' ').append(day.year)
            }
        }
    }

    /** "Hoy 16:00", "sáb 12 dic", "30 ene 2028, 9:00". */
    fun moment(utc: Long, hasTime: Boolean, now: Long): String {
        val label = day(clock.day(utc), now)
        if (!hasTime) return label
        val sep = if (label.firstOrNull()?.isDigit() == true || label.contains(' ')) ", " else " "
        return label + sep + time(utc)
    }

    fun due(task: NexoTask, now: Long): String = task.dueAt?.let { moment(it, task.dueHasTime, now) } ?: none

    /** How late: "hace 40 min", "hace 2 h", "hace 3 d"; empty when not late. */
    fun late(task: NexoTask, now: Long): String {
        val due = task.dueAt ?: return ""
        val end = if (task.dueHasTime) due else clock.at(clock.day(due).plusDays(1), 0)
        val minutes = (now - end) / LocalClock.MINUTE
        return when {
            minutes <= 0 -> ""
            minutes < 60 -> lateMinutes.replace("%1\$d", "$minutes")
            minutes < 48 * 60 -> lateHours.replace("%1\$d", "${minutes / 60}")
            else -> lateDays.replace("%1\$d", "${minutes / (24 * 60)}")
        }
    }
}

@Composable
internal fun rememberTaskFormat(zone: ZoneOffsets): TaskFormat {
    val weekdays = stringArrayResource(Res.array.nexo_tasks_weekdays)
    val months = stringArrayResource(Res.array.nexo_tasks_months)
    val today = stringResource(Res.string.nexo_tasks_today)
    val tomorrow = stringResource(Res.string.nexo_tasks_tomorrow)
    val yesterday = stringResource(Res.string.nexo_tasks_yesterday)
    val none = stringResource(Res.string.nexo_tasks_due_none)
    // Kept as templates ("hace %1$d min") and filled per task, so one lookup serves the whole list.
    val lm = stringResource(Res.string.nexo_tasks_late_minutes)
    val lh = stringResource(Res.string.nexo_tasks_late_hours)
    val ld = stringResource(Res.string.nexo_tasks_late_days)
    return remember(zone, weekdays, months, today, tomorrow, yesterday, none, lm, lh, ld) {
        TaskFormat(LocalClock(zone), weekdays, months, today, tomorrow, yesterday, none, lm, lh, ld)
    }
}
