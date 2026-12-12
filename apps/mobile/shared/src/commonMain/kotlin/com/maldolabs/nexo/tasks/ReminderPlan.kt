package com.maldolabs.nexo.tasks

import com.maldolabs.nexo.tasks.LocalClock.Companion.HOUR
import com.maldolabs.nexo.tasks.LocalClock.Companion.MINUTE

enum class ReminderKind { DaysAhead, DayOf, BeforeDue, Due, Overdue, Snoozed, Undated }

/** One reminder: [amount] is the days left (DaysAhead), the minutes left (BeforeDue) or the hours late (Overdue). */
data class Reminder(val taskId: String, val at: Long, val kind: ReminderKind, val amount: Long = 0)

/**
 * When a task reminds, from its deadline and urgency:
 *
 * - Normal: the day before, the morning of the day, at the deadline; once a day when late.
 * - Important: also halfway (for a week or more of notice), a week before (two weeks or more), two days before and
 *   two hours before; every two hours when late.
 * - Urgent: also five days before, a week before from ten days of notice, and 30 minutes before; every hour when late.
 *
 * A task without a deadline only reminds through the shared digest ([nextDigest]). Reminders outside the day's
 * reminder hours move to the start of the next day, except the one at the deadline itself.
 */
class ReminderPlan(zone: ZoneOffsets, settings: TaskReminderSettings) {
    private val clock = LocalClock(zone)
    private val settings = settings.normalized()

    /** Every reminder up to the deadline, in order: for the timeline of a task. */
    fun beforeDue(task: NexoTask): List<Reminder> {
        val due = task.dueAt ?: return emptyList()
        if (task.done || !settings.dated) return emptyList()
        val dueDay = clock.day(due)
        val created = task.createdAt
        val noticeDays = (dueDay.epochDay - clock.day(created).epochDay).toInt()
        val out = mutableListOf<Reminder>()
        fun add(at: Long, kind: ReminderKind, amount: Long = 0) { if (at > created && at <= due) out += Reminder(task.id, at, kind, amount) }

        val ahead = mutableSetOf<Int>().apply {
            add(1)
            when (task.urgency) {
                TaskUrgency.Normal -> if (noticeDays >= 14) add(7)
                TaskUrgency.Important -> { add(2); if (noticeDays >= 14) add(7); if (noticeDays >= 7) add(noticeDays / 2) }
                TaskUrgency.Urgent -> { add(2); add(5); if (noticeDays >= 10) add(7); if (noticeDays >= 6) add(noticeDays / 2) }
            }
        }.filter { it in 1..noticeDays }
        ahead.sortedDescending().forEach { days -> add(clock.at(dueDay.plusDays(-days), settings.morning), ReminderKind.DaysAhead, days.toLong()) }

        val morning = clock.at(dueDay, settings.morning)
        if (!task.dueHasTime || clock.minuteOfDay(due) >= settings.morning + 60) add(morning, ReminderKind.DayOf)
        if (task.dueHasTime) {
            val before = when (task.urgency) { TaskUrgency.Normal -> emptyList(); TaskUrgency.Important -> listOf(120L); TaskUrgency.Urgent -> listOf(120L, 30L) }
            before.forEach { minutes ->
                val at = due - minutes * MINUTE
                if (at > morning + 30 * MINUTE || clock.minuteOfDay(due) < settings.morning) add(at, ReminderKind.BeforeDue, minutes)
            }
            out += Reminder(task.id, due, ReminderKind.Due)
        }
        return out.map { if (it.kind == ReminderKind.Due) it else it.copy(at = inHours(it.at, due)) }
            .filter { it.at in (created + 1)..due }.distinctBy { it.at }.sortedBy { it.at }
    }

    /** The task's first reminder strictly after [after], or null. Snoozing hides everything before it. */
    fun next(task: NexoTask, after: Long): Reminder? {
        if (task.done) return null
        val snooze = task.snoozedUntil?.takeIf { it > after }
        if (snooze != null) return Reminder(task.id, snooze, ReminderKind.Snoozed)
        val from = maxOf(after, task.snoozedUntil ?: Long.MIN_VALUE)
        val due = task.dueAt ?: return null
        if (!settings.dated) return null
        beforeDue(task).firstOrNull { it.at > from }?.let { return it }
        if (!settings.insistOverdue) return null
        return overdueAfter(task, due, from)
    }

    private fun overdueAfter(task: NexoTask, due: Long, after: Long): Reminder {
        // A day-only deadline is late from the next morning; one with a time from the next interval after it.
        val start = if (task.dueHasTime) due else clock.at(clock.day(due).plusDays(1), settings.morning)
        val step = when (task.urgency) { TaskUrgency.Normal -> 0L; TaskUrgency.Important -> 2 * HOUR; TaskUrgency.Urgent -> HOUR }
        var at: Long = if (step == 0L) {
            var day = clock.day(maxOf(after, start))
            var candidate = clock.at(day, settings.morning)
            while (candidate <= after || candidate <= start) { day = day.plusDays(1); candidate = clock.at(day, settings.morning) }
            candidate
        } else {
            val first = start + step
            if (after < first) first else first + ((after - first) / step + 1) * step
        }
        at = nextInHours(at)
        val late = ((at - due) / HOUR).coerceAtLeast(0)
        return Reminder(task.id, at, ReminderKind.Overdue, late)
    }

    /** The next digest of undated tasks after [after], at [TaskReminderSettings.undatedEveryHours] steps from the day's start. */
    fun nextDigest(after: Long): Long? {
        if (!settings.undated) return null
        val step = settings.undatedEveryHours * 60
        var day = clock.day(after)
        repeat(3) {
            var minute = settings.dayStart
            while (minute <= settings.dayEnd) {
                val at = clock.at(day, minute)
                if (at > after) return at
                minute += step
            }
            day = day.plusDays(1)
        }
        return null
    }

    /** Before the day's start: moved to it; after the day's end: to the last moment of it, so it still comes before the deadline. */
    private fun inHours(at: Long, due: Long): Long {
        val minute = clock.minuteOfDay(at)
        val day = clock.day(at)
        return when {
            minute < settings.dayStart -> clock.at(day, settings.dayStart).coerceAtMost(due)
            minute > settings.dayEnd -> clock.at(day, settings.dayEnd)
            else -> at
        }
    }

    private fun nextInHours(at: Long): Long {
        val minute = clock.minuteOfDay(at)
        val day = clock.day(at)
        return when {
            minute < settings.dayStart -> clock.at(day, settings.dayStart)
            minute > settings.dayEnd -> clock.at(day.plusDays(1), settings.dayStart)
            else -> at
        }
    }
}
