package com.maldolabs.nexo.tasks

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The tasks of the app: one Room database (nexo-tasks.db) apart from the notebooks, so the open notebook format is
 * never touched. Reads are flows kept in memory (a few hundred small rows); writes run on [Dispatchers.IO] one at a
 * time and then re-plan the reminders. One instance per process ([get]).
 */
class NexoTasks private constructor(context: Context) : TasksStore {
    private val app = context.applicationContext
    private val db = Room.databaseBuilder(app, NexoTasksDatabase::class.java, "nexo-tasks.db").build()
    internal val dao = db.dao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writes = Mutex()
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override val tasks: StateFlow<List<NexoTask>> = dao.observeTasks().map { rows -> rows.map { it.toModel() } }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    override val projects: StateFlow<List<TaskProject>> = dao.observeProjects().map { rows -> rows.map { it.toModel() } }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    private val settingsFlow = MutableStateFlow(readSettings())
    override val settings: StateFlow<TaskReminderSettings> = settingsFlow.asStateFlow()

    /** Completion only changes through [setDone]: an editor closing right after the check must not undo it. */
    override fun save(task: NexoTask) = write {
        val old = dao.task(task.id)
        val kept = task.copy(completedAt = old?.completedAt ?: task.completedAt, updatedAt = System.currentTimeMillis())
        dao.upsert(kept.toEntity())
        dao.event(TaskEventEntity(taskId = task.id, at = kept.updatedAt, type = if (old == null) "created" else "edited", detail = summary(kept)))
        if (old?.dueAt != kept.dueAt || old?.urgency != kept.urgency.name) TaskNotifications.cancel(app, task.id)
    }

    override fun setDone(id: String, done: Boolean) = write {
        val now = System.currentTimeMillis()
        dao.setCompleted(id, if (done) now else null, now)
        dao.event(TaskEventEntity(taskId = id, at = now, type = if (done) "completed" else "reopened"))
        if (done) TaskNotifications.cancel(app, id)
    }

    fun snooze(id: String, until: Long) = write {
        val now = System.currentTimeMillis()
        dao.snooze(id, until, now)
        dao.event(TaskEventEntity(taskId = id, at = now, type = "snoozed", detail = "until=$until"))
        TaskNotifications.cancel(app, id)
    }

    override fun delete(id: String) = write {
        dao.delete(id)
        dao.event(TaskEventEntity(taskId = id, at = System.currentTimeMillis(), type = "deleted"))
        TaskNotifications.cancel(app, id)
        TaskInk.delete(app, id)
    }

    override fun saveProject(project: TaskProject) = write(reschedule = false) { dao.upsertProject(project.toEntity()) }

    override fun deleteProject(id: String) = write(reschedule = false) { dao.clearProject(id); dao.deleteProject(id) }

    override fun saveSettings(settings: TaskReminderSettings) {
        val s = settings.normalized()
        settingsFlow.value = s
        prefs.edit().putBoolean("dated", s.dated).putBoolean("undated", s.undated).putInt("undatedEveryHours", s.undatedEveryHours)
            .putInt("dayStart", s.dayStart).putInt("dayEnd", s.dayEnd).putInt("morning", s.morning).putBoolean("insistOverdue", s.insistOverdue).apply()
        scope.launch { TaskReminders.check(app) }
    }

    internal fun record(taskId: String, type: String, detail: String = "") = scope.launch { dao.event(TaskEventEntity(taskId = taskId, at = System.currentTimeMillis(), type = type, detail = detail)) }

    private fun write(reschedule: Boolean = true, block: suspend () -> Unit) {
        scope.launch {
            writes.withLock { block() }
            if (reschedule) TaskReminders.check(app)
        }
    }

    private fun readSettings() = TaskReminderSettings(
        dated = prefs.getBoolean("dated", true), undated = prefs.getBoolean("undated", true), undatedEveryHours = prefs.getInt("undatedEveryHours", 2),
        dayStart = prefs.getInt("dayStart", 8 * 60), dayEnd = prefs.getInt("dayEnd", 21 * 60), morning = prefs.getInt("morning", 9 * 60),
        insistOverdue = prefs.getBoolean("insistOverdue", true),
    ).normalized()

    private fun summary(task: NexoTask) = "due=${task.dueAt ?: "none"};time=${task.dueHasTime};urgency=${task.urgency};project=${task.projectId.orEmpty()};tags=${task.tags.joinToString("|")}"

    companion object {
        internal const val PREFS = "nexo-tasks"
        @Volatile private var instance: NexoTasks? = null
        fun get(context: Context): NexoTasks = instance ?: synchronized(this) { instance ?: NexoTasks(context).also { instance = it } }
    }
}
