package com.maldolabs.nexo.tasks

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.allient.folio.R
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Task reminder notifications. Each urgency has its own channel, so its sound and vibration can be changed in the
 * system settings: normal is quiet, important uses the default sound, urgent rings like an alarm. Undated tasks come
 * together in one digest notification.
 */
internal object TaskNotifications {
    const val NORMAL = "nexo-tasks-normal"
    const val IMPORTANT = "nexo-tasks-important"
    const val URGENT = "nexo-tasks-urgent"
    const val UNDATED = "nexo-tasks-undated"
    private const val DIGEST_ID = 0x7A51
    const val ACTION_OPEN = "com.maldolabs.nexo.tasks.OPEN"
    const val EXTRA_TASK = "com.maldolabs.nexo.tasks.TASK_ID"

    fun channel(kind: String) = when (kind) { "important" -> IMPORTANT; "urgent" -> URGENT; "undated" -> UNDATED; else -> NORMAL }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val r = context.resources
        manager.createNotificationChannels(listOf(
            NotificationChannel(NORMAL, r.getString(R.string.nexo_tasks_channel_normal), NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(IMPORTANT, r.getString(R.string.nexo_tasks_channel_important), NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(URGENT, r.getString(R.string.nexo_tasks_channel_urgent), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                enableVibration(true)
            },
            NotificationChannel(UNDATED, r.getString(R.string.nexo_tasks_channel_undated), NotificationManager.IMPORTANCE_DEFAULT),
        ))
    }

    fun allowed(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun post(context: Context, task: NexoTask, reminder: Reminder, project: String?, now: Long) {
        if (!allowed(context)) return
        ensureChannels(context)
        val r = context.resources
        val title = when (reminder.kind) {
            ReminderKind.DaysAhead -> if (reminder.amount == 1L) r.getString(R.string.nexo_tasks_n_tomorrow, task.title) else r.getString(R.string.nexo_tasks_n_days, reminder.amount.toInt(), task.title)
            ReminderKind.DayOf -> r.getString(R.string.nexo_tasks_n_today, task.title)
            ReminderKind.BeforeDue -> if (reminder.amount >= 60) r.getString(R.string.nexo_tasks_n_hours, (reminder.amount / 60).toInt(), task.title)
                else r.getString(R.string.nexo_tasks_n_minutes, reminder.amount.toInt(), task.title)
            ReminderKind.Due -> r.getString(R.string.nexo_tasks_n_due, task.title)
            ReminderKind.Overdue -> if (reminder.amount >= 1) r.getString(R.string.nexo_tasks_n_late_hours, reminder.amount.toInt(), task.title) else r.getString(R.string.nexo_tasks_n_late, task.title)
            else -> r.getString(R.string.nexo_tasks_n_reminder, task.title)
        }
        val detail = listOfNotNull(
            task.dueAt?.let { r.getString(R.string.nexo_tasks_n_due_at, when_(it, task.dueHasTime)) },
            project, task.origin?.let { r.getString(R.string.nexo_tasks_n_page, it.notebookTitle, it.pageNumber) },
        ).joinToString(" · ")
        val channel = when (task.urgency) { TaskUrgency.Normal -> NORMAL; TaskUrgency.Important -> IMPORTANT; TaskUrgency.Urgent -> URGENT }
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.nexo_ic_task)
            .setColor(0xFF2F7A68.toInt())
            .setContentTitle(title)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOf(detail, task.notes).filter { it.isNotBlank() }.joinToString("\n")))
            .setWhen(now).setShowWhen(true)
            .setCategory(if (task.urgency == TaskUrgency.Urgent) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(when (task.urgency) { TaskUrgency.Normal -> NotificationCompat.PRIORITY_LOW; TaskUrgency.Important -> NotificationCompat.PRIORITY_DEFAULT; TaskUrgency.Urgent -> NotificationCompat.PRIORITY_HIGH })
            .setAutoCancel(true)
            .setContentIntent(open(context, task.id))
            .addAction(0, r.getString(R.string.nexo_tasks_n_done), action(context, TaskActionReceiver.ACTION_DONE, task.id))
            .addAction(0, r.getString(R.string.nexo_tasks_n_later), action(context, TaskActionReceiver.ACTION_SNOOZE, task.id))
            .addAction(0, r.getString(R.string.nexo_tasks_n_open), open(context, task.id))
            .build()
        notify(context, id(task.id), notification)
    }

    fun postDigest(context: Context, tasks: List<NexoTask>, projects: Map<String, String>) {
        if (!allowed(context) || tasks.isEmpty()) return
        ensureChannels(context)
        val r = context.resources
        val lines = tasks.sortedBy { it.createdAt }.map { t -> t.title + (t.origin?.notebookTitle?.let { " ($it)" } ?: t.projectId?.let(projects::get)?.let { " ($it)" } ?: "") }
        val style = NotificationCompat.InboxStyle().also { s -> lines.take(6).forEach(s::addLine) }
        if (lines.size > 6) style.setSummaryText(r.getString(R.string.nexo_tasks_n_more, lines.size - 6))
        val notification = NotificationCompat.Builder(context, UNDATED)
            .setSmallIcon(R.drawable.nexo_ic_task)
            .setColor(0xFF2F7A68.toInt())
            .setContentTitle(r.getQuantityString(R.plurals.nexo_tasks_n_undated, tasks.size, tasks.size))
            .setContentText(lines.joinToString(", "))
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open(context, null))
            .addAction(0, r.getString(R.string.nexo_tasks_n_set_dates), open(context, null))
            .addAction(0, r.getString(R.string.nexo_tasks_n_digest_later), action(context, TaskActionReceiver.ACTION_SNOOZE_DIGEST, null))
            .build()
        notify(context, DIGEST_ID, notification)
    }

    fun cancel(context: Context, taskId: String) = NotificationManagerCompat.from(context).cancel(id(taskId))
    fun cancelDigest(context: Context) = NotificationManagerCompat.from(context).cancel(DIGEST_ID)

    private fun notify(context: Context, id: Int, notification: android.app.Notification) {
        try { NotificationManagerCompat.from(context).notify(id, notification) } catch (_: SecurityException) { }
    }

    private fun id(taskId: String) = ("task:$taskId").hashCode()

    private fun when_(at: Long, hasTime: Boolean): String {
        val locale = Locale.getDefault()
        val day = android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEdMMM")
        val text = java.text.SimpleDateFormat(day, locale).format(Date(at))
        return if (hasTime) text + ", " + DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(Date(at)) else text
    }

    private fun open(context: Context, taskId: String?): PendingIntent {
        val intent = Intent(context, com.allient.folio.MainActivity::class.java).setAction(ACTION_OPEN)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (taskId != null) intent.putExtra(EXTRA_TASK, taskId)
        return PendingIntent.getActivity(context, ("open:" + taskId.orEmpty()).hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun action(context: Context, action: String, taskId: String?): PendingIntent {
        val intent = Intent(context, TaskActionReceiver::class.java).setAction(action)
        if (taskId != null) intent.putExtra(TaskActionReceiver.EXTRA_TASK, taskId)
        return PendingIntent.getBroadcast(context, (action + taskId.orEmpty()).hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
