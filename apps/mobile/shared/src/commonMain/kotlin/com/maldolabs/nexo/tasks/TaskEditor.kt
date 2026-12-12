package com.maldolabs.nexo.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.allient.folio.home.LocalHomeStyle
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.NotebookText
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * One task, full screen: title, description, deadline, urgency, project, tags, when it reminds and where it was written.
 * Changes are kept when leaving (as in Google Tasks); a new task with no title is dropped.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TaskEditor(task: NexoTask, isNew: Boolean, projects: List<TaskProject>, store: TasksStore, host: TasksHost, format: TaskFormat,
                        settings: TaskReminderSettings, onDismiss: () -> Unit) {
    var title by rememberSaveable(task.id) { mutableStateOf(task.title) }
    var notes by rememberSaveable(task.id) { mutableStateOf(task.notes) }
    var tagsText by rememberSaveable(task.id) { mutableStateOf(task.tags.joinToString(", ") { "#$it" }) }
    var urgency by rememberSaveable(task.id) { mutableStateOf(task.urgency.name) }
    var projectId by rememberSaveable(task.id) { mutableStateOf(task.projectId) }
    var dueAt by rememberSaveable(task.id) { mutableStateOf(task.dueAt) }
    var hasTime by rememberSaveable(task.id) { mutableStateOf(task.dueHasTime) }
    var pickingDue by rememberSaveable { mutableStateOf(false) }
    var newProject by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val now = host.now()
    val edited = task.copy(title = title.trim(), notes = notes.trim(), tags = parseTags(tagsText), urgency = TaskUrgency.of(urgency), projectId = projectId,
        dueAt = dueAt, dueHasTime = hasTime, snoozedUntil = if (dueAt != task.dueAt) null else task.snoozedUntil)
    fun close() {
        val changed = edited != task
        if (edited.title.isNotEmpty() && (isNew || changed)) store.save(edited.copy(updatedAt = host.now()))
        onDismiss()
    }
    val style = LocalHomeStyle.current
    Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        // Full screen: kept clear of the status bar and the camera cutout, whose corner covered the old Save button.
        Surface(Modifier.fillMaxSize().testTag("task-editor"), color = TaskColors.Background) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
                TopBack(stringResource(if (isNew) Res.string.nexo_tasks_new else Res.string.nexo_tasks_task), ::close)
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)
                    .widthIn(max = 720.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        if (!isNew) TaskCheck(task.done, TaskUrgency.of(urgency), stringResource(if (task.done) Res.string.nexo_tasks_mark_open else Res.string.nexo_tasks_mark_done),
                            { store.setDone(task.id, !task.done) }, size = 26)
                        OutlinedTextField(title, { title = it }, Modifier.weight(1f).testTag("task-title"), placeholder = { Text(stringResource(Res.string.nexo_tasks_title_hint)) },
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                    }
                    OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth().padding(top = 8.dp).testTag("task-notes"), minLines = 2,
                        placeholder = { Text(stringResource(Res.string.nexo_tasks_notes_hint)) }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))

                    Label(stringResource(Res.string.nexo_tasks_due))
                    Surface(onClick = { pickingDue = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("task-due"), shape = RoundedCornerShape(12.dp),
                        color = TaskColors.Card, border = androidx.compose.foundation.BorderStroke(1.dp, TaskColors.Line)) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(dueAt?.let { format.moment(it, hasTime, now) } ?: stringResource(Res.string.nexo_tasks_due_none), Modifier.weight(1f), fontSize = 15.sp,
                                color = if (dueAt == null) TaskColors.ImportantText else TaskColors.Ink)
                            Text(stringResource(Res.string.nexo_tasks_change), color = style.accent, fontSize = 13.sp)
                        }
                    }
                    Label(stringResource(Res.string.nexo_tasks_urgency))
                    UrgencyChoices(TaskUrgency.of(urgency)) { urgency = it.name }
                    Label(stringResource(Res.string.nexo_tasks_project))
                    ProjectChoices(projects, projectId, { projectId = it }, onNew = { newProject = true })
                    Label(stringResource(Res.string.nexo_tasks_tags))
                    OutlinedTextField(tagsText, { tagsText = it }, Modifier.fillMaxWidth().testTag("task-tags"), singleLine = true,
                        placeholder = { Text(stringResource(Res.string.nexo_tasks_tags_hint)) }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None))

                    ReminderTimeline(edited, settings, host, format)

                    task.origin?.let { origin ->
                        Surface(onClick = { close(); host.openOrigin(origin) }, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).testTag("task-open-origin"),
                            shape = RoundedCornerShape(14.dp), color = TaskColors.Card, border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEEE9DE))) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (host.inkPreview != null) Box(Modifier.size(96.dp, 48.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFFBFAF6))
                                    .border(1.dp, Color(0xFFEEE9DE), RoundedCornerShape(8.dp))) { host.inkPreview.invoke(task.id, Modifier.fillMaxSize()) }
                                else Icon(Lucide.NotebookText, null, Modifier.size(24.dp), tint = style.accent)
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(stringResource(Res.string.nexo_tasks_open_notebook), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TaskColors.Ink)
                                    Text(stringResource(Res.string.nexo_tasks_page, origin.notebookTitle, origin.pageNumber), fontSize = 12.5.sp, color = TaskColors.Muted)
                                }
                                Icon(Lucide.ChevronRight, null, tint = style.accent)
                            }
                        }
                    }
                    if (!isNew) {
                        val meta = buildList {
                            add(stringResource(Res.string.nexo_tasks_created, format.moment(task.createdAt, true, now)))
                            if (task.device.isNotEmpty()) add(stringResource(Res.string.nexo_tasks_device, task.device))
                            task.completedAt?.let { add(stringResource(Res.string.nexo_tasks_completed, format.moment(it, true, now))) }
                        }
                        Text(meta.joinToString("\n"), Modifier.padding(top = 14.dp, start = 4.dp), fontSize = 12.sp, color = TaskColors.Muted, lineHeight = 18.sp)
                    }
                }
                // Save and Delete stay at the foot of the form, large and away from the screen corners.
                HorizontalDivider(color = TaskColors.Line)
                Row(Modifier.fillMaxWidth().widthIn(max = 720.dp).padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (!isNew) OutlinedButton(onClick = { confirmDelete = true }, Modifier.height(56.dp).testTag("task-delete"), shape = RoundedCornerShape(28.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, TaskColors.Urgent)) {
                        Text(stringResource(Res.string.nexo_tasks_delete), color = TaskColors.Urgent, fontSize = 15.sp)
                    }
                    Button(onClick = ::close, enabled = title.isNotBlank(), modifier = Modifier.weight(1f).height(56.dp).testTag("task-save"), shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = style.accent)) {
                        Text(stringResource(Res.string.nexo_tasks_save_task), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (pickingDue) DueDialog(dueAt, hasTime, host, format, onDismiss = { pickingDue = false }) { at, timed -> dueAt = at; hasTime = timed; pickingDue = false }
        if (newProject) ProjectNameDialog("", onDismiss = { newProject = false }) { name ->
            val existing = projects.firstOrNull { it.name.equals(name, ignoreCase = true) }
            val project = existing ?: TaskProject(newTaskId(), name, createdAt = host.now()).also(store::saveProject)
            projectId = project.id; newProject = false
        }
        if (confirmDelete) ConfirmDialog(stringResource(Res.string.nexo_tasks_delete_question), stringResource(Res.string.nexo_tasks_delete_detail), stringResource(Res.string.nexo_tasks_delete),
            onDismiss = { confirmDelete = false }) { confirmDelete = false; store.delete(task.id); onDismiss() }
    }
}

@Composable
internal fun Label(text: String) = Text(text, Modifier.padding(top = 16.dp, bottom = 7.dp, start = 2.dp), fontSize = 12.5.sp, color = TaskColors.Muted)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UrgencyChoices(value: TaskUrgency, onChange: (TaskUrgency) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TaskUrgency.entries.forEach { u ->
            TaskChoice(stringResource(when (u) { TaskUrgency.Normal -> Res.string.nexo_tasks_normal; TaskUrgency.Important -> Res.string.nexo_tasks_important; TaskUrgency.Urgent -> Res.string.nexo_tasks_urgent }),
                value == u, { onChange(u) }, chosenColor = when (u) { TaskUrgency.Normal -> TaskColors.Ink; TaskUrgency.Important -> TaskColors.Important; TaskUrgency.Urgent -> TaskColors.Urgent }, tag = "urgency-${u.name}")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProjectChoices(projects: List<TaskProject>, value: String?, onChange: (String?) -> Unit, onNew: () -> Unit) {
    val accent = LocalHomeStyle.current.accent
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TaskChoice(stringResource(Res.string.nexo_tasks_no_project), value == null || projects.none { it.id == value }, { onChange(null) })
        projects.sortedBy { it.name.lowercase() }.forEach { p -> TaskChoice(p.name, value == p.id, { onChange(p.id) }, chosenColor = accent) }
        TaskChoice(stringResource(Res.string.nexo_tasks_new_project), false, onNew, tag = "task-new-project")
    }
}

/** The reminders of a task, past ones faded, and what happens if it is late. */
@Composable
private fun ReminderTimeline(task: NexoTask, settings: TaskReminderSettings, host: TasksHost, format: TaskFormat) {
    val now = host.now()
    val accent = LocalHomeStyle.current.accent
    val plan = remember(task, settings) { ReminderPlan(host.zone, settings).beforeDue(task.copy(createdAt = minOf(task.createdAt, now))) }
    Column(Modifier.fillMaxWidth().padding(top = 16.dp).clip(RoundedCornerShape(14.dp)).background(TaskColors.Card).border(1.dp, Color(0xFFEEE9DE), RoundedCornerShape(14.dp)).padding(14.dp)) {
        Text(stringResource(Res.string.nexo_tasks_when), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TaskColors.Ink)
        val detail = when {
            task.dueAt == null -> if (settings.undated) stringResource(Res.string.nexo_tasks_when_undated, settings.undatedEveryHours) else stringResource(Res.string.nexo_tasks_when_off)
            !settings.dated -> stringResource(Res.string.nexo_tasks_when_off)
            else -> stringResource(Res.string.nexo_tasks_when_detail)
        }
        Text(detail, Modifier.padding(top = 2.dp, bottom = 8.dp), fontSize = 12.sp, color = TaskColors.Muted, lineHeight = 17.sp)
        plan.forEach { r ->
            val past = r.at <= now
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val color = when (r.kind) { ReminderKind.Due -> TaskColors.Urgent; ReminderKind.BeforeDue -> TaskColors.Important; else -> accent }
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (past) Color(0xFFD5D9D7) else color))
                Text(format.moment(r.at, true, now), Modifier.padding(start = 10.dp).width(150.dp), fontSize = 13.sp, color = if (past) TaskColors.Muted else TaskColors.Ink)
                Text(when (r.kind) {
                    ReminderKind.DaysAhead -> if (r.amount == 1L) stringResource(Res.string.nexo_tasks_r_day) else stringResource(Res.string.nexo_tasks_r_days, r.amount.toInt())
                    ReminderKind.DayOf -> stringResource(Res.string.nexo_tasks_r_dayof)
                    ReminderKind.BeforeDue -> if (r.amount >= 60) stringResource(Res.string.nexo_tasks_r_hours, (r.amount / 60).toInt()) else stringResource(Res.string.nexo_tasks_r_minutes, r.amount.toInt())
                    else -> stringResource(Res.string.nexo_tasks_r_due)
                }, fontSize = 12.5.sp, color = TaskColors.Muted)
            }
        }
        if (task.dueAt != null && settings.dated && settings.insistOverdue) Text(stringResource(when (task.urgency) {
            TaskUrgency.Normal -> Res.string.nexo_tasks_after_normal; TaskUrgency.Important -> Res.string.nexo_tasks_after_important; TaskUrgency.Urgent -> Res.string.nexo_tasks_after_urgent
        }), Modifier.padding(top = 6.dp), fontSize = 12.sp, color = TaskColors.Urgent, lineHeight = 17.sp)
    }
}

@Composable
internal fun ProjectNameDialog(initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(Res.string.nexo_tasks_project)) }, text = {
        OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth().testTag("project-name"), singleLine = true, label = { Text(stringResource(Res.string.nexo_tasks_project_name)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
    }, confirmButton = { TextButton(onClick = { onDone(name.trim()) }, enabled = name.isNotBlank(), modifier = Modifier.testTag("project-save")) { Text(stringResource(Res.string.nexo_tasks_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.nexo_tasks_cancel)) } })
}

@Composable
internal fun ConfirmDialog(title: String, detail: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(detail) },
        confirmButton = { TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm")) { Text(action, color = TaskColors.Urgent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.nexo_tasks_cancel)) } })
}

/** One task by id, as the editor shows it (from a page mark); nothing while it is not loaded or was deleted. */
@Composable
fun TaskDetail(store: TasksStore, host: TasksHost, taskId: String, onDismiss: () -> Unit) {
    val tasks by store.tasks.collectAsState()
    val projects by store.projects.collectAsState()
    val settings by store.settings.collectAsState()
    val format = rememberTaskFormat(host.zone)
    val task = tasks.firstOrNull { it.id == taskId } ?: return
    TaskEditor(task, isNew = false, projects, store, host, format, settings, onDismiss)
}
