package com.maldolabs.nexo.tasks

import com.maldolabs.nexo.tasks.LocalClock.Companion.HOUR
import com.maldolabs.nexo.tasks.LocalClock.Companion.MINUTE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TasksLogicTest {
    /** Mexico City, no daylight saving: UTC-6. */
    private val zone = ZoneOffsets { -6 * HOUR }
    private val clock = LocalClock(zone)
    private val today = LocalDay(2026, 12, 11) // a Friday
    private fun at(day: LocalDay, h: Int, m: Int = 0) = clock.at(day, h * 60 + m)
    private fun task(due: Long?, urgency: TaskUrgency = TaskUrgency.Normal, created: Long = at(today, 14), hasTime: Boolean = true) =
        NexoTask("t", "Enviar manual", urgency = urgency, dueAt = due, dueHasTime = hasTime, createdAt = created)

    @Test fun civilDaysRoundTrip() {
        assertEquals(4, today.weekday)
        for (d in listOf(LocalDay(1970, 1, 1), LocalDay(2000, 2, 29), LocalDay(2028, 1, 30), LocalDay(1969, 12, 31)))
            assertEquals(d, LocalDay.fromEpochDay(d.epochDay))
        assertEquals(0L, LocalDay(1970, 1, 1).epochDay)
        val t = at(today, 23, 30)
        assertEquals(today, clock.day(t)); assertEquals(23 * 60 + 30, clock.minuteOfDay(t))
    }

    @Test fun urgentTenDaysAheadRemindsAsPlanned() {
        val dueDay = today.plusDays(10)
        val plan = ReminderPlan(zone, TaskReminderSettings()).beforeDue(task(at(dueDay, 12), TaskUrgency.Urgent))
        val days = plan.filter { it.kind == ReminderKind.DaysAhead }.map { it.amount }
        assertEquals(listOf(7L, 5L, 2L, 1L), days)
        assertTrue(plan.all { clock.minuteOfDay(it.at) == 9 * 60 || it.kind != ReminderKind.DaysAhead })
        assertEquals(listOf(at(dueDay, 9), at(dueDay, 10), at(dueDay, 11, 30), at(dueDay, 12)),
            plan.filter { clock.day(it.at) == dueDay }.map { it.at })
        assertEquals(ReminderKind.Due, plan.last().kind)
    }

    @Test fun normalTomorrowRemindsTheMorningAndAtTheDeadline() {
        val tomorrow = today.plusDays(1)
        val plan = ReminderPlan(zone, TaskReminderSettings()).beforeDue(task(at(tomorrow, 16)))
        assertEquals(listOf(at(tomorrow, 9) to ReminderKind.DayOf, at(tomorrow, 16) to ReminderKind.Due), plan.map { it.at to it.kind })
    }

    @Test fun lateTasksInsistByUrgencyInsideTheDayHours() {
        val plan = ReminderPlan(zone, TaskReminderSettings())
        val due = at(today, 12)
        assertEquals(at(today, 13), plan.next(task(due, TaskUrgency.Urgent, at(today, 8)), at(today, 12))!!.at)
        assertEquals(at(today, 14), plan.next(task(due, TaskUrgency.Important, at(today, 8)), at(today, 12, 30))!!.at)
        assertEquals(at(today.plusDays(1), 9), plan.next(task(due, TaskUrgency.Normal, at(today, 8)), at(today, 12))!!.at)
        // 21:30 is after the day's hours: the next one is at the start of tomorrow.
        assertEquals(at(today.plusDays(1), 8), plan.next(task(due, TaskUrgency.Urgent, at(today, 8)), at(today, 21, 10))!!.at)
    }

    @Test fun snoozeHidesEarlierRemindersAndRemindsOnce() {
        val plan = ReminderPlan(zone, TaskReminderSettings())
        val snoozed = task(at(today, 12), TaskUrgency.Urgent, at(today, 8)).copy(snoozedUntil = at(today, 15))
        assertEquals(ReminderKind.Snoozed, plan.next(snoozed, at(today, 13))!!.kind)
        assertEquals(at(today, 16), plan.next(snoozed, at(today, 15))!!.at)
    }

    @Test fun undatedDigestFollowsTheStepAndTheDayHours() {
        val plan = ReminderPlan(zone, TaskReminderSettings(undatedEveryHours = 2))
        assertEquals(at(today, 14), plan.nextDigest(at(today, 13)))
        assertEquals(at(today.plusDays(1), 8), plan.nextDigest(at(today, 20, 30)))
        assertNull(ReminderPlan(zone, TaskReminderSettings(undated = false)).nextDigest(at(today, 13)))
        assertNull(plan.next(task(null), at(today, 13)))
    }

    @Test fun readsDeadlinesFromWriting() {
        fun read(text: String) = DueDateReader.read(text, today, 14 * 60)
        read("Enviar manual de usuario mañana 4pm").let {
            assertEquals("Enviar manual de usuario", it.title); assertEquals(DueGuess(today.plusDays(1), 16 * 60), it.due)
        }
        read("Cotización para hoy antes de las 12").let { assertEquals("Cotización", it.title); assertEquals(DueGuess(today, 12 * 60), it.due) }
        read("Renovar dominio 30 de enero del 2028").let { assertEquals("Renovar dominio", it.title); assertEquals(DueGuess(LocalDay(2028, 1, 30), null), it.due) }
        read("Pagar renta 30/01/2028").let { assertEquals(LocalDay(2028, 1, 30), it.due!!.day) }
        read("Demo el lunes a las 10:30").let { assertEquals("Demo", it.title); assertEquals(DueGuess(LocalDay(2026, 12, 14), 10 * 60 + 30), it.due) }
        read("Llamar a Paco a las 4").let { assertEquals("Llamar a Paco", it.title); assertEquals(DueGuess(today, 16 * 60), it.due) }
        read("Revisar versión 2.1 con 3 copias").let { assertEquals("Revisar versión 2.1 con 3 copias", it.title); assertNull(it.due) }
        read("Reunión 5 de enero").let { assertEquals(LocalDay(2027, 1, 5), it.due!!.day) }
        read("Send report tomorrow 9am").let { assertEquals("Send report", it.title); assertEquals(DueGuess(today.plusDays(1), 9 * 60), it.due) }
        read("Junta mañana por la mañana").let { assertEquals("Junta", it.title); assertEquals(DueGuess(today.plusDays(1), 9 * 60), it.due) }
    }

    @Test fun groupsByDate() {
        val now = at(today, 13)
        val tasks = listOf(
            task(at(today, 12)).copy(id = "late"), task(null).copy(id = "undated"), task(at(today, 18)).copy(id = "today"),
            task(at(today.plusDays(1), 9)).copy(id = "tomorrow"), task(at(today.plusDays(4), 9)).copy(id = "week"),
            task(at(today.plusDays(40), 9)).copy(id = "later"), task(at(today, 9)).copy(id = "done", completedAt = now - MINUTE),
        )
        val groups = TaskGroups.byDate(tasks, now, clock) { it.name }
        assertEquals(TaskBucket.entries.map { it.name }, groups.map { it.key })
        assertEquals(listOf("late", "undated", "today", "tomorrow", "week", "later", "done"), groups.map { it.tasks.single().id })
        assertEquals(3, TaskGroups.attention(tasks, now, clock))
    }
}
