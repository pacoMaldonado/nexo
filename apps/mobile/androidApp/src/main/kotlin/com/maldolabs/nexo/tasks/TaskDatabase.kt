package com.maldolabs.nexo.tasks

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

/** One task. Origin columns are null for tasks not written in a notebook. */
@Entity(tableName = "tasks", indices = [Index("notebookId"), Index("completedAt"), Index("dueAt"), Index("projectId")])
internal data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notes: String,
    val projectId: String?,
    /** JSON array of tag strings. */
    val tags: String,
    val urgency: String,
    val dueAt: Long?,
    val dueHasTime: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long?,
    val snoozedUntil: Long?,
    val notebookId: String?,
    val notebookTitle: String?,
    val pageId: String?,
    val pageNumber: Int?,
    /** JSON array of stroke ids. */
    val strokeIds: String?,
    val originX: Float?, val originY: Float?, val originWidth: Float?, val originHeight: Float?,
    val writtenText: String?,
    val language: String?,
    val device: String,
    val appVersion: String,
    val timeZone: String,
)

@Entity(tableName = "projects")
internal data class ProjectEntity(@PrimaryKey val id: String, val name: String, val color: Long, val createdAt: Long)

/**
 * The history of a task (created, edited, completed, reopened, snoozed, notified, deleted), kept for later automation.
 * Rows of deleted tasks stay: they are what happened.
 */
@Entity(tableName = "task_events", indices = [Index("taskId")])
internal data class TaskEventEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val taskId: String, val at: Long, val type: String, val detail: String = "")

@Dao
internal interface TaskDao {
    @Query("SELECT * FROM tasks") fun observeTasks(): Flow<List<TaskEntity>>
    @Query("SELECT * FROM tasks WHERE completedAt IS NULL") suspend fun openTasks(): List<TaskEntity>
    @Query("SELECT * FROM tasks WHERE id = :id") suspend fun task(id: String): TaskEntity?
    @Upsert suspend fun upsert(task: TaskEntity)
    @Query("UPDATE tasks SET completedAt = :completedAt, snoozedUntil = NULL, updatedAt = :at WHERE id = :id") suspend fun setCompleted(id: String, completedAt: Long?, at: Long)
    @Query("UPDATE tasks SET snoozedUntil = :until, updatedAt = :at WHERE id = :id") suspend fun snooze(id: String, until: Long, at: Long)
    @Query("DELETE FROM tasks WHERE id = :id") suspend fun delete(id: String)
    @Query("UPDATE tasks SET projectId = NULL WHERE projectId = :projectId") suspend fun clearProject(projectId: String)

    @Query("SELECT * FROM projects") fun observeProjects(): Flow<List<ProjectEntity>>
    @Upsert suspend fun upsertProject(project: ProjectEntity)
    @Query("DELETE FROM projects WHERE id = :id") suspend fun deleteProject(id: String)
    @Query("SELECT * FROM projects") suspend fun projects(): List<ProjectEntity>

    @Insert suspend fun event(event: TaskEventEntity)
}

@Database(entities = [TaskEntity::class, ProjectEntity::class, TaskEventEntity::class], version = 1, exportSchema = true)
internal abstract class NexoTasksDatabase : RoomDatabase() {
    abstract fun dao(): TaskDao
}

internal fun TaskEntity.toModel() = NexoTask(
    id = id, title = title, notes = notes, projectId = projectId, tags = jsonList(tags), urgency = TaskUrgency.of(urgency),
    dueAt = dueAt, dueHasTime = dueHasTime, createdAt = createdAt, updatedAt = updatedAt, completedAt = completedAt, snoozedUntil = snoozedUntil,
    origin = if (notebookId == null || pageId == null) null else TaskOrigin(notebookId, notebookTitle.orEmpty(), pageId, pageNumber ?: 1,
        jsonList(strokeIds), originX ?: 0f, originY ?: 0f, originWidth ?: 0f, originHeight ?: 0f, writtenText.orEmpty(), language.orEmpty()),
    device = device, appVersion = appVersion, timeZone = timeZone,
)

internal fun NexoTask.toEntity() = TaskEntity(
    id = id, title = title, notes = notes, projectId = projectId, tags = JSONArray(tags).toString(), urgency = urgency.name,
    dueAt = dueAt, dueHasTime = dueHasTime, createdAt = createdAt, updatedAt = updatedAt, completedAt = completedAt, snoozedUntil = snoozedUntil,
    notebookId = origin?.notebookId, notebookTitle = origin?.notebookTitle, pageId = origin?.pageId, pageNumber = origin?.pageNumber,
    strokeIds = origin?.let { JSONArray(it.strokeIds).toString() }, originX = origin?.x, originY = origin?.y, originWidth = origin?.width, originHeight = origin?.height,
    writtenText = origin?.writtenText, language = origin?.language, device = device, appVersion = appVersion, timeZone = timeZone,
)

internal fun ProjectEntity.toModel() = TaskProject(id, name, color, createdAt)
internal fun TaskProject.toEntity() = ProjectEntity(id, name, color, createdAt)

private fun jsonList(text: String?): List<String> = if (text.isNullOrEmpty()) emptyList() else runCatching {
    JSONArray(text).let { array -> List(array.length()) { array.getString(it) } }
}.getOrDefault(emptyList())
