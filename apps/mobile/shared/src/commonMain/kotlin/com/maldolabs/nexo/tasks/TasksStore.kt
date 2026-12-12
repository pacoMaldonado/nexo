package com.maldolabs.nexo.tasks

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.StateFlow

/** Tasks, projects and reminder settings, kept by the platform (Room on Android). Writes are fire and forget. */
interface TasksStore {
    val tasks: StateFlow<List<NexoTask>>
    val projects: StateFlow<List<TaskProject>>
    val settings: StateFlow<TaskReminderSettings>
    fun save(task: NexoTask)
    fun setDone(id: String, done: Boolean)
    fun delete(id: String)
    fun saveProject(project: TaskProject)
    fun deleteProject(id: String)
    fun saveSettings(settings: TaskReminderSettings)
}

/** What the tasks screens need from the platform. */
class TasksHost(
    val now: () -> Long,
    val zone: ZoneOffsets,
    /** Opens the notebook page a task was written on. */
    val openOrigin: (TaskOrigin) -> Unit,
    /** The task's own handwriting, cut from the page when it was captured; null when there is none. */
    val inkPreview: (@Composable (taskId: String, modifier: Modifier) -> Unit)? = null,
    /** Notifications are off for the app (Android 13+ permission, or turned off in system settings). */
    val notificationsBlocked: () -> Boolean = { false },
    val requestNotifications: () -> Unit = {},
    /** Exact-time alarms are not allowed: reminders may come some minutes late. */
    val exactAlarmsBlocked: () -> Boolean = { false },
    val allowExactAlarms: () -> Unit = {},
    /** Opens where the system lets the app run in the background (HarmonyOS app launch); null where it is not needed. */
    val openBackgroundSettings: (() -> Unit)? = null,
    /** Opens the system settings of one reminder channel ("normal", "important", "urgent", "undated"). */
    val openChannelSettings: ((String) -> Unit)? = null,
)
