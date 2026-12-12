package com.maldolabs.nexo.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maldolabs.nexo.design.NexoTheme
import knotes.shared.generated.resources.Res
import knotes.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/**
 * "Today" on the library's home: up to three open tasks that need attention (overdue first, then today, then those
 * without a deadline), each closable with its check, and a link to the Tasks section. Nothing when there are none.
 */
@Composable
fun TodayTasksCard(store: TasksStore, host: TasksHost, onOpenTasks: () -> Unit, onOpenTask: (String) -> Unit, modifier: Modifier = Modifier) {
    val tasks by store.tasks.collectAsState()
    val format = rememberTaskFormat(host.zone)
    val now = host.now()
    val shown = remember(tasks, now / 60_000) {
        val order = listOf(TaskBucket.Overdue, TaskBucket.Today, TaskBucket.Undated)
        TaskGroups.sorted(tasks.filter { !it.done }).map { it to TaskGroups.bucket(it, now, format.clock) }.filter { it.second in order }
            .sortedBy { order.indexOf(it.second) }.take(3)
    }
    if (shown.isEmpty()) return
    val c = NexoTheme.colors
    Column(modifier.fillMaxWidth().testTag("home-today")) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.nexo_tasks_today), Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface)
            Text(stringResource(Res.string.nexo_tasks_see_all), Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpenTasks).padding(horizontal = 10.dp, vertical = 6.dp),
                fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.primary)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surfaceContainer).padding(vertical = 4.dp)) {
            shown.forEach { (task, bucket) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onOpenTask(task.id) }.padding(start = 6.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    TaskCheck(false, task.urgency, stringResource(Res.string.nexo_tasks_mark_done), { store.setDone(task.id, true) })
                    Column(Modifier.weight(1f).padding(start = 4.dp)) {
                        Text(task.title, fontSize = 14.sp, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        task.origin?.let { Text(stringResource(Res.string.nexo_tasks_page, it.notebookTitle, it.pageNumber), fontSize = 12.sp, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    when (bucket) {
                        TaskBucket.Overdue -> TaskPill(format.due(task, now), c.errorContainer, c.onErrorContainer)
                        TaskBucket.Undated -> TaskPill(format.none, c.surfaceContainerHigh, c.onSurfaceVariant)
                        else -> TaskPill(format.due(task, now), c.soonContainer, c.onSoonContainer)
                    }
                }
            }
        }
    }
}
