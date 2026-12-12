package com.maldolabs.nexo.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allient.folio.home.LocalHomeStyle
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.BellOff
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Menu
import com.composables.icons.lucide.NotebookText
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.X
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.*
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * The Tasks section: tasks grouped by when they are due (or by notebook, or by project), filters, and the editor.
 * [openTaskId] opens one task (from a notification or a page mark); [onMenu] shows the library menu on narrow screens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(store: TasksStore, host: TasksHost, onMenu: (() -> Unit)?, openTaskId: String? = null, onOpenTaskHandled: () -> Unit = {}) {
    val tasks by store.tasks.collectAsState()
    val projects by store.projects.collectAsState()
    val settings by store.settings.collectAsState()
    val format = rememberTaskFormat(host.zone)
    val style = LocalHomeStyle.current
    // Buckets ("today", "late") move with the clock: refreshed on the minute.
    val now by produceState(host.now()) { while (true) { delay(60_000 - value % 60_000 + 50); value = host.now() } }
    var viewName by rememberSaveable { mutableStateOf(TaskView.ByDate.name) }
    val view = TaskView.entries.firstOrNull { it.name == viewName } ?: TaskView.ByDate
    var urgentOnly by rememberSaveable { mutableStateOf(false) }
    var tag by rememberSaveable { mutableStateOf<String?>(null) }
    var projectFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var allDone by rememberSaveable { mutableStateOf(false) }
    var projectMenu by remember { mutableStateOf<String?>(null) }
    var renameProject by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteProject by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(openTaskId) { if (openTaskId != null) { editing = openTaskId; settingsOpen = false; onOpenTaskHandled() } }

    if (settingsOpen) { TaskSettingsScreen(settings, store::saveSettings, host, format, onBack = { settingsOpen = false }); return }

    val filter = TaskFilter(urgentOnly, tag, projectFilter, if (searching) query else "")
    val shown = tasks.filter { filter.matches(it, projects) }
    val bucketNames = mapOf(
        TaskBucket.Overdue to stringResource(Res.string.nexo_tasks_overdue), TaskBucket.Undated to stringResource(Res.string.nexo_tasks_undated),
        TaskBucket.Today to stringResource(Res.string.nexo_tasks_today), TaskBucket.Tomorrow to stringResource(Res.string.nexo_tasks_tomorrow),
        TaskBucket.ThisWeek to stringResource(Res.string.nexo_tasks_this_week), TaskBucket.Later to stringResource(Res.string.nexo_tasks_later),
        TaskBucket.Done to stringResource(Res.string.nexo_tasks_done),
    )
    val noNotebook = stringResource(Res.string.nexo_tasks_no_notebook)
    val noProject = stringResource(Res.string.nexo_tasks_no_project)
    val groups = remember(shown, view, now, projects, bucketNames) {
        when (view) {
            TaskView.ByDate -> TaskGroups.byDate(shown, now, format.clock) { bucketNames.getValue(it) }
            TaskView.ByNotebook -> TaskGroups.byKey(shown, { it.origin?.notebookId }, { id -> shown.firstOrNull { it.origin?.notebookId == id }?.origin?.notebookTitle.orEmpty() }, noNotebook)
            TaskView.ByProject -> TaskGroups.byKey(shown, { it.projectId?.takeIf { id -> projects.any { p -> p.id == id } } }, { id -> projects.firstOrNull { it.id == id }?.name.orEmpty() }, noProject)
        }
    }
    val tags = remember(tasks) { tasks.filter { !it.done }.flatMap { it.tags }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(8).map { it.key } }

    Box(Modifier.fillMaxSize().background(TaskColors.Background).testTag("tasks-screen")) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onMenu != null) IconButton(onClick = onMenu) { Icon(Lucide.Menu, stringResource(Res.string.nexo_tasks_menu), tint = TaskColors.Ink) }
                else Spacer(Modifier.width(12.dp))
                if (searching) OutlinedTextField(query, { query = it }, Modifier.weight(1f).testTag("tasks-search-field"), singleLine = true,
                    placeholder = { Text(stringResource(Res.string.nexo_tasks_search)) })
                else Text(stringResource(Res.string.nexo_tasks_title), Modifier.weight(1f), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = TaskColors.Ink, letterSpacing = (-.3).sp)
                IconButton(onClick = { searching = !searching; if (!searching) query = "" }, Modifier.testTag("tasks-search")) {
                    Icon(if (searching) Lucide.X else Lucide.Search, stringResource(Res.string.nexo_tasks_search), tint = TaskColors.Ink)
                }
                IconButton(onClick = { settingsOpen = true }, Modifier.testTag("tasks-settings")) { Icon(Lucide.Settings, stringResource(Res.string.nexo_tasks_settings), tint = TaskColors.Ink) }
            }
            TaskSegments(TaskView.entries.map { v -> stringResource(when (v) { TaskView.ByDate -> Res.string.nexo_tasks_view_date; TaskView.ByNotebook -> Res.string.nexo_tasks_view_notebook; TaskView.ByProject -> Res.string.nexo_tasks_view_project }) },
                TaskView.entries.indexOf(view), TaskView.entries.map { "tasks-view-${it.name}" }, { viewName = TaskView.entries[it].name },
                Modifier.fillMaxWidth().widthIn(max = 560.dp).padding(horizontal = 16.dp, vertical = 6.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val open = tasks.count { !it.done }
                TaskChoice("${stringResource(Res.string.nexo_tasks_filter_all)} · $open", !urgentOnly && tag == null && projectFilter == null, { urgentOnly = false; tag = null; projectFilter = null })
                TaskChoice("${stringResource(Res.string.nexo_tasks_urgent)} · ${tasks.count { !it.done && it.urgency == TaskUrgency.Urgent }}", urgentOnly, { urgentOnly = !urgentOnly }, chosenColor = TaskColors.Urgent)
                projects.sortedBy { it.name.lowercase() }.forEach { p -> TaskChoice(p.name, projectFilter == p.id, { projectFilter = if (projectFilter == p.id) null else p.id }, chosenColor = style.accent) }
                tags.forEach { t -> TaskChoice("#$t", tag == t, { tag = if (tag == t) null else t }) }
            }
            if (host.notificationsBlocked()) Notice(stringResource(Res.string.nexo_tasks_notifications_off), stringResource(Res.string.nexo_tasks_allow), host.requestNotifications)
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp)) {
                if (groups.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(if (tasks.isEmpty()) Res.string.nexo_tasks_empty else Res.string.nexo_tasks_empty_filter), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = TaskColors.Ink)
                        if (tasks.isEmpty()) Text(stringResource(Res.string.nexo_tasks_empty_hint), Modifier.padding(top = 8.dp).widthIn(max = 420.dp), fontSize = 13.sp, color = TaskColors.Muted, lineHeight = 19.sp)
                    }
                }
                groups.forEach { group ->
                    val doneGroup = group.bucket == TaskBucket.Done
                    item(key = "h:${group.key}") {
                        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(group.title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = when (group.bucket) { TaskBucket.Overdue -> TaskColors.Urgent; TaskBucket.Undated -> TaskColors.ImportantText; else -> TaskColors.Ink })
                            Text("  ${group.tasks.size}" + if (group.bucket == TaskBucket.Undated) " · " + stringResource(Res.string.nexo_tasks_undated_hint) else "",
                                Modifier.weight(1f), fontSize = 12.sp, color = TaskColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (view == TaskView.ByProject && projects.any { it.id == group.key }) Box {
                                IconButton(onClick = { projectMenu = group.key }) { Icon(Lucide.EllipsisVertical, stringResource(Res.string.nexo_tasks_project_options), tint = TaskColors.Muted) }
                                DropdownMenu(projectMenu == group.key, { projectMenu = null }) {
                                    DropdownMenuItem(text = { Text(stringResource(Res.string.nexo_tasks_rename_project)) }, onClick = { renameProject = group.key; projectMenu = null })
                                    DropdownMenuItem(text = { Text(stringResource(Res.string.nexo_tasks_delete_project)) }, onClick = { deleteProject = group.key; projectMenu = null })
                                }
                            }
                        }
                    }
                    val list = if (doneGroup && !allDone) group.tasks.take(5) else group.tasks
                    items(list, key = { "${group.key}:${it.id}" }) { task ->
                        TaskRow(task, projects, now, format, host, showOrigin = view != TaskView.ByNotebook, showProject = view != TaskView.ByProject,
                            onToggle = { store.setDone(task.id, !task.done) }, onOpen = { editing = task.id })
                    }
                    if (doneGroup && group.tasks.size > 5) item(key = "more-done") {
                        TextButton(onClick = { allDone = !allDone }) {
                            Text(if (allDone) stringResource(Res.string.nexo_tasks_show_less) else stringResource(Res.string.nexo_tasks_show_all_done, group.tasks.size), color = style.accent)
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(onClick = { editing = NEW }, modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp).testTag("tasks-new"),
            containerColor = com.maldolabs.nexo.design.NexoTheme.colors.primaryContainer, contentColor = com.maldolabs.nexo.design.NexoTheme.colors.onPrimaryContainer, shape = RoundedCornerShape(20.dp), icon = { Icon(Lucide.Plus, null) }, text = { Text(stringResource(Res.string.nexo_tasks_new)) })
    }

    editing?.let { id ->
        val existing = tasks.firstOrNull { it.id == id }
        if (id != NEW && existing == null) { LaunchedEffect(id) { if (tasks.isNotEmpty()) editing = null }; return@let }
        val draft = existing ?: remember(id) { NexoTask(newTaskId(), "", projectId = projectFilter, createdAt = host.now()) }
        TaskEditor(draft, isNew = existing == null, projects, store, host, format, settings, onDismiss = { editing = null })
    }
    renameProject?.let { id -> projects.firstOrNull { it.id == id }?.let { p ->
        ProjectNameDialog(p.name, onDismiss = { renameProject = null }) { store.saveProject(p.copy(name = it)); renameProject = null }
    } }
    deleteProject?.let { id -> projects.firstOrNull { it.id == id }?.let { p ->
        ConfirmDialog(stringResource(Res.string.nexo_tasks_delete_project_question, p.name), stringResource(Res.string.nexo_tasks_delete_project_detail),
            stringResource(Res.string.nexo_tasks_delete), onDismiss = { deleteProject = null }) { store.deleteProject(id); if (projectFilter == id) projectFilter = null; deleteProject = null }
    } }
}

internal const val NEW = "new"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskRow(task: NexoTask, projects: List<TaskProject>, now: Long, format: TaskFormat, host: TasksHost, showOrigin: Boolean, showProject: Boolean,
                    onToggle: () -> Unit, onOpen: () -> Unit) {
    val style = LocalHomeStyle.current
    val bucket = TaskGroups.bucket(task, now, format.clock)
    val edge = when { task.done -> Color.Transparent; task.urgency == TaskUrgency.Urgent -> TaskColors.Urgent; task.urgency == TaskUrgency.Important -> TaskColors.Important; else -> Color.Transparent }
    Surface(onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("task-row"), shape = RoundedCornerShape(20.dp),
        color = if (task.done) TaskColors.Background else com.maldolabs.nexo.design.NexoTheme.colors.surfaceContainerLow,
        border = if (task.done) androidx.compose.foundation.BorderStroke(1.dp, TaskColors.Line) else null) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
            Box(Modifier.padding(vertical = 14.dp).width(4.dp).height(40.dp).clip(RoundedCornerShape(2.dp)).background(edge))
            Row(Modifier.weight(1f).padding(end = 12.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.Top) {
                TaskCheck(task.done, task.urgency, stringResource(if (task.done) Res.string.nexo_tasks_mark_open else Res.string.nexo_tasks_mark_done), onToggle)
                if (task.origin != null && host.inkPreview != null && !task.done)
                    Box(Modifier.padding(top = 8.dp, end = 10.dp).size(74.dp, 40.dp).clip(RoundedCornerShape(8.dp)).background(TaskColors.Background)
                        .border(1.dp, TaskColors.Line, RoundedCornerShape(8.dp))) { host.inkPreview.invoke(task.id, Modifier.fillMaxSize()) }
                Column(Modifier.weight(1f).padding(top = 10.dp)) {
                    Text(task.title, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        color = if (task.done) TaskColors.Muted else TaskColors.Ink, textDecoration = if (task.done) TextDecoration.LineThrough else null)
                    if (task.notes.isNotBlank() && !task.done) Text(task.notes, Modifier.padding(top = 2.dp), fontSize = 12.5.sp, color = TaskColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (task.done) TaskPill(stringResource(Res.string.nexo_tasks_done_at, format.moment(task.completedAt ?: now, true, now)), Color.Transparent, TaskColors.Muted)
                        else when (bucket) {
                            TaskBucket.Overdue -> TaskPill(format.due(task, now) + " · " + format.late(task, now), TaskColors.UrgentSoft, TaskColors.Urgent)
                            TaskBucket.Undated -> TaskPill(format.none, Color.Transparent, TaskColors.ImportantText, dashed = TaskColors.Important)
                            TaskBucket.Today, TaskBucket.Tomorrow -> TaskPill(format.due(task, now), TaskColors.ImportantSoft, TaskColors.ImportantText)
                            else -> TaskPill(format.due(task, now))
                        }
                        if (showProject) projects.firstOrNull { it.id == task.projectId }?.let { Text(it.name, fontSize = 11.5.sp, color = style.accent, fontWeight = FontWeight.Medium, maxLines = 1) }
                        task.tags.take(3).forEach { Text("#$it", fontSize = 11.5.sp, color = TaskColors.Muted, maxLines = 1) }
                        if (showOrigin) task.origin?.let { o ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Lucide.NotebookText, null, Modifier.size(12.dp), tint = TaskColors.Muted)
                                Text(" " + stringResource(Res.string.nexo_tasks_page, o.notebookTitle, o.pageNumber), fontSize = 11.5.sp, color = TaskColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Notice(text: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(14.dp)).background(TaskColors.ImportantSoft)
        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Lucide.BellOff, null, Modifier.size(18.dp), tint = TaskColors.ImportantText)
        Text(text, Modifier.weight(1f).padding(horizontal = 10.dp), fontSize = 12.5.sp, color = TaskColors.ImportantText, lineHeight = 17.sp)
        TextButton(onClick = onAction) { Text(action, color = TaskColors.ImportantText, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
internal fun TopBack(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, Modifier.testTag("tasks-back")) { Icon(Lucide.ArrowLeft, stringResource(Res.string.nexo_tasks_back), tint = TaskColors.Ink) }
        Text(title, Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TaskColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}
