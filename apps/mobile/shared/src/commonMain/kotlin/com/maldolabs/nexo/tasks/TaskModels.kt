package com.maldolabs.nexo.tasks

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

enum class TaskUrgency { Normal, Important, Urgent;
    companion object { fun of(name: String?) = entries.firstOrNull { it.name == name } ?: Normal }
}

/**
 * Where a task was written: the notebook and page, the strokes the lasso took (their box in page fractions) and what
 * the handwriting reader made of them. Titles are kept as they were, so a renamed or deleted notebook still shows
 * where the task came from.
 */
data class TaskOrigin(
    val notebookId: String,
    val notebookTitle: String,
    val pageId: String,
    /** 1-based, as the page counter shows it. */
    val pageNumber: Int,
    val strokeIds: List<String> = emptyList(),
    val x: Float = 0f, val y: Float = 0f, val width: Float = 0f, val height: Float = 0f,
    val writtenText: String = "",
    val language: String = "",
)

/**
 * A to-do. [dueAt] is the deadline in epoch milliseconds; with [dueHasTime] false only its local day counts.
 * Everything else that was known when it was written (device, app version, time zone) is kept for later automation.
 */
data class NexoTask(
    val id: String,
    val title: String,
    val notes: String = "",
    val projectId: String? = null,
    val tags: List<String> = emptyList(),
    val urgency: TaskUrgency = TaskUrgency.Normal,
    val dueAt: Long? = null,
    val dueHasTime: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    val completedAt: Long? = null,
    /** A "remind me later" from a notification: nothing reminds before it, and it reminds once at that time. */
    val snoozedUntil: Long? = null,
    val origin: TaskOrigin? = null,
    val device: String = "",
    val appVersion: String = "",
    val timeZone: String = "",
) {
    val done get() = completedAt != null
}

data class TaskProject(val id: String, val name: String, val color: Long = 0xFF2F7A68, val createdAt: Long = 0L)

/** How and when reminders come. Minutes are minutes after local midnight. */
data class TaskReminderSettings(
    val dated: Boolean = true,
    val undated: Boolean = true,
    val undatedEveryHours: Int = 2,
    val dayStart: Int = 8 * 60,
    val dayEnd: Int = 21 * 60,
    val morning: Int = 9 * 60,
    val insistOverdue: Boolean = true,
) {
    fun normalized() = copy(
        undatedEveryHours = undatedEveryHours.coerceIn(1, 24),
        dayStart = dayStart.coerceIn(0, 23 * 60),
        dayEnd = dayEnd.coerceIn(dayStart.coerceIn(0, 23 * 60) + 60, 24 * 60 - 1),
        morning = morning.coerceIn(dayStart.coerceIn(0, 23 * 60), dayEnd.coerceIn(0, 24 * 60 - 1)),
    )
}

@OptIn(ExperimentalUuidApi::class)
fun newTaskId(): String = Uuid.random().toString()

/** Tags as typed: "#Entregable, llamar" gives ["entregable", "llamar"]. */
fun parseTags(text: String): List<String> = text.split(',', ' ', '\n').map { it.trim().trimStart('#').lowercase() }.filter { it.isNotEmpty() }.distinct()
