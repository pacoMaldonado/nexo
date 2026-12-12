package com.maldolabs.nexo.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.allient.folio.home.LocalHomeStyle
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * The quick sheet a lasso opens over a notebook: the title read from the handwriting (editable), the deadline it
 * mentioned as a suggestion, urgency and project. One tap on Save is enough; with no deadline the task still reminds.
 * [readTitle] and [suggestion] arrive once the handwriting is read ([reading] meanwhile).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickTaskSheet(store: TasksStore, host: TasksHost, draft: NexoTask, context: List<String>, reading: Boolean, readTitle: String?,
                   suggestion: Pair<Long, Boolean>?, onDone: (saved: Boolean) -> Unit) {
    val projects by store.projects.collectAsState()
    val settings by store.settings.collectAsState()
    val format = rememberTaskFormat(host.zone)
    val accent = LocalHomeStyle.current.accent
    var title by rememberSaveable(draft.id) { mutableStateOf(draft.title) }
    var typed by rememberSaveable(draft.id) { mutableStateOf(false) }
    var dueAt by rememberSaveable(draft.id) { mutableStateOf(draft.dueAt) }
    var hasTime by rememberSaveable(draft.id) { mutableStateOf(draft.dueHasTime) }
    var dueChoice by rememberSaveable(draft.id) { mutableStateOf("none") }
    var urgency by rememberSaveable(draft.id) { mutableStateOf(draft.urgency.name) }
    var projectId by rememberSaveable(draft.id) { mutableStateOf(draft.projectId) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var newProject by rememberSaveable { mutableStateOf(false) }
    var details by rememberSaveable { mutableStateOf(false) }
    // The reading comes in after the sheet opens; it fills the title and the deadline unless the user already chose.
    LaunchedEffect(readTitle) { if (readTitle != null && !typed) title = readTitle }
    LaunchedEffect(suggestion) { if (suggestion != null && dueChoice == "none") { dueAt = suggestion.first; hasTime = suggestion.second; dueChoice = "suggested" } }
    val now = host.now()
    val clock = format.clock
    val today = clock.day(now)
    fun task() = draft.copy(title = title.trim(), dueAt = dueAt, dueHasTime = hasTime, urgency = TaskUrgency.of(urgency), projectId = projectId, updatedAt = host.now())
    fun setDay(choice: String, day: LocalDay?) {
        dueChoice = choice
        if (day == null) { dueAt = null; hasTime = true } else { dueAt = clock.at(day, 23 * 60 + 59); hasTime = false }
    }
    if (details) {
        TaskEditor(task(), isNew = true, projects, store, host, format, settings, onDismiss = { onDone(true) })
        return
    }
    Dialog(onDismissRequest = { onDone(false) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().clickable(MutableInteractionSource(), null) { onDone(false) }.imePadding(), contentAlignment = Alignment.BottomCenter) {
            Surface(Modifier.fillMaxWidth().widthIn(max = 640.dp).clickable(MutableInteractionSource(), null) {}.testTag("quick-task"),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp), color = com.maldolabs.nexo.design.LocalNexoColors.current.surfaceContainerLow) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 20.dp)) {
                    Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).background(com.maldolabs.nexo.design.LocalNexoColors.current.outline, RoundedCornerShape(2.dp)))
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(Res.string.nexo_tasks_new), Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TaskColors.Ink)
                        TextButton(onClick = { details = true }, enabled = title.isNotBlank(), modifier = Modifier.testTag("quick-task-more")) { Text(stringResource(Res.string.nexo_tasks_more), color = accent) }
                        Button(onClick = { store.save(task()); onDone(true) }, enabled = title.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = accent),
                            modifier = Modifier.testTag("quick-task-save")) { Text(stringResource(Res.string.nexo_tasks_save)) }
                    }
                    OutlinedTextField(title, { title = it; typed = true }, Modifier.fillMaxWidth().testTag("quick-task-title"),
                        label = { Text(stringResource(if (reading) Res.string.nexo_tasks_reading else Res.string.nexo_tasks_read_hint)) },
                        trailingIcon = if (reading) ({ CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = accent) }) else null,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                    FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        context.forEach { TaskPill(it, TaskColors.Chip, TaskColors.Muted) }
                    }
                    Label(stringResource(Res.string.nexo_tasks_due))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (suggestion != null) TaskChoice(stringResource(Res.string.nexo_tasks_suggested, format.moment(suggestion.first, suggestion.second, now)), dueChoice == "suggested",
                            { dueChoice = "suggested"; dueAt = suggestion.first; hasTime = suggestion.second }, chosenColor = accent, suggested = dueChoice != "suggested", tag = "quick-due-suggested")
                        TaskChoice(stringResource(Res.string.nexo_tasks_today), dueChoice == "today", { setDay("today", today) }, chosenColor = accent, tag = "quick-due-today")
                        TaskChoice(stringResource(Res.string.nexo_tasks_tomorrow), dueChoice == "tomorrow", { setDay("tomorrow", today.plusDays(1)) }, chosenColor = accent)
                        TaskChoice(if (dueChoice == "picked" && dueAt != null) format.moment(dueAt!!, hasTime, now) else stringResource(Res.string.nexo_tasks_pick_date),
                            dueChoice == "picked", { picking = true }, chosenColor = accent, tag = "quick-due-pick")
                        TaskChoice(stringResource(Res.string.nexo_tasks_due_none), dueChoice == "none", { setDay("none", null) }, chosenColor = TaskColors.Ink, tag = "quick-due-none")
                    }
                    if (dueChoice == "none") Text(stringResource(Res.string.nexo_tasks_undated_quick, settings.undatedEveryHours), Modifier.padding(top = 6.dp, start = 2.dp),
                        fontSize = 12.sp, color = TaskColors.ImportantText)
                    Label(stringResource(Res.string.nexo_tasks_urgency))
                    UrgencyChoices(TaskUrgency.of(urgency)) { urgency = it.name }
                    Label(stringResource(Res.string.nexo_tasks_project))
                    ProjectChoices(projects, projectId, { projectId = it }, onNew = { newProject = true })
                    Box(Modifier.height(4.dp).width(1.dp))
                }
            }
        }
        if (picking) DueDialog(dueAt, hasTime, host, format, onDismiss = { picking = false }) { at, timed ->
            dueAt = at; hasTime = timed; dueChoice = if (at == null) "none" else "picked"; picking = false
        }
        if (newProject) ProjectNameDialog("", onDismiss = { newProject = false }) { name ->
            val project = projects.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: TaskProject(newTaskId(), name, createdAt = host.now()).also(store::saveProject)
            projectId = project.id; newProject = false
        }
    }
}
