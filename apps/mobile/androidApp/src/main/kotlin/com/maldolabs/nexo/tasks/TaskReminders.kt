package com.maldolabs.nexo.tasks

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Delivers due reminders and arms the next one. Only one alarm is ever set: the earliest reminder of all open tasks
 * (and of the undated digest). When it rings, every reminder since the last check is delivered, at most one per task
 * (after the tablet was off for a day, a late urgent task reminds once, not 24 times), and the next alarm is set.
 *
 * HarmonyOS can drop alarms of apps it closed, so an hourly WorkManager job runs the same check while there are open
 * tasks; boot, app update, and time or time-zone changes re-plan too.
 */
internal object TaskReminders {
    private val lock = Mutex()
    private const val LAST = "last-check"
    private const val WORK = "nexo-task-reminders"
    /** "Later" on the digest: no digest before this time. */
    const val DIGEST_AFTER = "digest-after"
    /** Reminders this close are delivered now instead of arming an alarm for a few seconds later. */
    private const val EARLY = 30_000L

    val zone = ZoneOffsets { TimeZone.getDefault().getOffset(it).toLong() }

    suspend fun check(context: Context, now: Long = System.currentTimeMillis()) = lock.withLock {
        val app = context.applicationContext
        val store = NexoTasks.get(app)
        val prefs = app.getSharedPreferences(NexoTasks.PREFS, Context.MODE_PRIVATE)
        val open = store.dao.openTasks().map { it.toModel() }
        val settings = store.settings.value
        val plan = ReminderPlan(zone, settings)
        val horizon = now + EARLY
        // First run: nothing from the past is delivered.
        val last = prefs.getLong(LAST, 0L).takeIf { it in 1..horizon } ?: now
        val projects = store.dao.projects().associate { it.id to it.name }

        for (task in open) {
            var cursor = last
            var due: Reminder? = null
            var steps = 0
            while (steps++ < 500) {
                val next = plan.next(task, cursor) ?: break
                if (next.at > horizon) break
                due = next; cursor = next.at
            }
            due?.let { TaskNotifications.post(app, task, it, projects[task.projectId], now); store.record(task.id, "notified", "${it.kind}:${it.at}") }
        }
        val undated = open.filter { it.dueAt == null && it.snoozedUntil?.let { s -> s > now } != true }
        val digest = plan.nextDigest(last)
        // A task written minutes ago needs no reminder yet: the digest waits for those older than an hour.
        val waiting = undated.filter { now - it.createdAt >= 60 * 60_000L }
        val digestLater = prefs.getLong(DIGEST_AFTER, 0L)
        if (digest != null && digest <= horizon && waiting.isNotEmpty() && now >= digestLater) TaskNotifications.postDigest(app, waiting, projects)
        prefs.edit().putLong(LAST, horizon).apply()

        val next = (open.mapNotNull { plan.next(it, horizon)?.at } + listOfNotNull(if (undated.isNotEmpty()) plan.nextDigest(horizon) else null)).minOrNull()
        arm(app, next)
        safetyNet(app, open.isNotEmpty())
    }

    private fun arm(context: Context, at: Long?) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = PendingIntent.getBroadcast(context, 0, Intent(context, TaskAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (at == null) { alarms.cancel(intent); return }
        try {
            if (canExact(context)) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }

    fun canExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

    private fun safetyNet(context: Context, needed: Boolean) {
        val work = WorkManager.getInstance(context)
        if (needed) work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<TaskReminderWorker>(1, TimeUnit.HOURS).build())
        else work.cancelUniqueWork(WORK)
    }

    /** For receivers: runs [check] past onReceive's return. */
    fun checkAsync(receiver: BroadcastReceiver, context: Context) {
        val pending = receiver.goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try { check(context) } finally { pending.finish() }
        }
    }
}

/** The one reminder alarm. */
class TaskAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = TaskReminders.checkAsync(this, context)
}

/** Boot, app update and clock changes: alarms are gone or point at the wrong time. */
class TaskSystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> TaskReminders.checkAsync(this, context)
        }
    }
}

/** "Done" and "Later" on a notification. */
class TaskActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = NexoTasks.get(context)
        when (intent.action) {
            ACTION_DONE -> intent.getStringExtra(EXTRA_TASK)?.let { store.setDone(it, true) }
            ACTION_SNOOZE -> intent.getStringExtra(EXTRA_TASK)?.let { store.snooze(it, System.currentTimeMillis() + 60 * 60_000L) }
            ACTION_SNOOZE_DIGEST -> {
                TaskNotifications.cancelDigest(context)
                // The digest skips its next turn and comes back on the one after.
                val skip = ReminderPlan(TaskReminders.zone, store.settings.value).nextDigest(System.currentTimeMillis()) ?: return
                context.getSharedPreferences(NexoTasks.PREFS, Context.MODE_PRIVATE).edit().putLong(TaskReminders.DIGEST_AFTER, skip + 60_000L).apply()
            }
        }
    }

    companion object {
        const val ACTION_DONE = "com.maldolabs.nexo.tasks.DONE"
        const val ACTION_SNOOZE = "com.maldolabs.nexo.tasks.SNOOZE"
        const val ACTION_SNOOZE_DIGEST = "com.maldolabs.nexo.tasks.SNOOZE_DIGEST"
        const val EXTRA_TASK = "taskId"
    }
}

class TaskReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result { TaskReminders.check(applicationContext); return Result.success() }
}
