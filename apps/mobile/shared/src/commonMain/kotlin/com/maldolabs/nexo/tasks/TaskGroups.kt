package com.maldolabs.nexo.tasks

enum class TaskBucket { Overdue, Undated, Today, Tomorrow, ThisWeek, Later, Done }

/** A heading and its tasks. [key] is a bucket name, a notebook id or a project id. */
data class TaskGroup(val key: String, val title: String, val tasks: List<NexoTask>, val bucket: TaskBucket? = null)

enum class TaskView { ByDate, ByNotebook, ByProject }

/** Which tasks the list shows. */
data class TaskFilter(val urgentOnly: Boolean = false, val tag: String? = null, val projectId: String? = null, val query: String = "") {
    fun matches(task: NexoTask, projects: List<TaskProject>): Boolean {
        if (urgentOnly && task.urgency != TaskUrgency.Urgent) return false
        if (tag != null && tag !in task.tags) return false
        if (projectId != null && task.projectId != projectId) return false
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        val project = projects.firstOrNull { it.id == task.projectId }?.name.orEmpty()
        return listOf(task.title, task.notes, project, task.origin?.notebookTitle.orEmpty(), task.tags.joinToString(" ")).any { it.lowercase().contains(q) }
    }
}

object TaskGroups {
    fun bucket(task: NexoTask, now: Long, clock: LocalClock): TaskBucket {
        if (task.done) return TaskBucket.Done
        val due = task.dueAt ?: return TaskBucket.Undated
        val today = clock.day(now)
        val day = clock.day(due)
        val late = if (task.dueHasTime) due < now else day < today
        return when {
            late -> TaskBucket.Overdue
            day == today -> TaskBucket.Today
            day == today.plusDays(1) -> TaskBucket.Tomorrow
            day.epochDay - today.epochDay <= 7 -> TaskBucket.ThisWeek
            else -> TaskBucket.Later
        }
    }

    /** Open tasks first by deadline (urgent first on the same minute), done ones most recent first. */
    fun sorted(tasks: List<NexoTask>): List<NexoTask> {
        val (done, open) = tasks.partition { it.done }
        return open.sortedWith(compareBy<NexoTask>({ it.dueAt ?: Long.MAX_VALUE }, { -it.urgency.ordinal }, { -it.createdAt })) +
            done.sortedByDescending { it.completedAt }
    }

    fun byDate(tasks: List<NexoTask>, now: Long, clock: LocalClock, title: (TaskBucket) -> String): List<TaskGroup> {
        val buckets = sorted(tasks).groupBy { bucket(it, now, clock) }
        return TaskBucket.entries.mapNotNull { b -> buckets[b]?.let { TaskGroup(b.name, title(b), it, b) } }
    }

    /** Groups by a key (notebook or project); open groups before the one holding only done tasks, [none] last. */
    fun byKey(tasks: List<NexoTask>, key: (NexoTask) -> String?, name: (String) -> String, none: String): List<TaskGroup> {
        val groups = sorted(tasks).groupBy(key)
        return groups.entries.sortedWith(compareBy({ it.key == null }, { e -> e.value.all { it.done } }, { e -> e.key?.let(name)?.lowercase() }))
            .map { (k, list) -> TaskGroup(k ?: "none", k?.let(name) ?: none, list) }
    }

    /** What the sidebar counts: open tasks late, due today or without a deadline. */
    fun attention(tasks: List<NexoTask>, now: Long, clock: LocalClock) =
        tasks.count { !it.done && bucket(it, now, clock) in setOf(TaskBucket.Overdue, TaskBucket.Today, TaskBucket.Undated) }
}
