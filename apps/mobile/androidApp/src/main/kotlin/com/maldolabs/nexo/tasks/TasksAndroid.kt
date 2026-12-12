package com.maldolabs.nexo.tasks

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.allient.folio.HandwritingRecognizer
import com.allient.folio.InkStroke
import com.allient.folio.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** A task to open, from a notification ("" opens the list only). The library consumes it. */
object TaskNavigation {
    val request = MutableStateFlow<String?>(null)

    /** True when [intent] came from a task notification; the request is then set. */
    fun handle(intent: Intent?): Boolean {
        if (intent?.action != TaskNotifications.ACTION_OPEN) return false
        request.value = intent.getStringExtra(TaskNotifications.EXTRA_TASK).orEmpty()
        return true
    }
}

/**
 * The Android side of the task screens: notification and exact-alarm permissions, HarmonyOS background settings,
 * channel settings and the handwriting previews. Built again when the app comes back to the front, so a permission
 * granted in the system settings shows at once.
 */
@Composable
fun rememberTasksHost(openOrigin: (TaskOrigin) -> Unit): TasksHost {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    // Catches up on reminders missed while the app was closed, and re-arms the alarm.
    LaunchedEffect(Unit) { TaskReminders.check(context) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        tick++
        if (!granted) openAppNotificationSettings(context)
    }
    return remember(tick, openOrigin) {
        TasksHost(
            now = System::currentTimeMillis,
            zone = TaskReminders.zone,
            openOrigin = openOrigin,
            inkPreview = { id, modifier -> TaskInk.Preview(id, modifier) },
            notificationsBlocked = { !TaskNotifications.allowed(context) },
            requestNotifications = {
                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else openAppNotificationSettings(context)
            },
            exactAlarmsBlocked = { !TaskReminders.canExact(context) },
            allowExactAlarms = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                    start(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
            },
            openBackgroundSettings = if (isHuawei()) ({ openHuaweiLaunchSettings(context) }) else null,
            openChannelSettings = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ({ kind ->
                TaskNotifications.ensureChannels(context)
                start(context, Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, TaskNotifications.channel(kind)))
            }) else null,
        )
    }
}

private fun isHuawei() = Build.MANUFACTURER.equals("HUAWEI", true) || Build.MANUFACTURER.equals("HONOR", true)

private fun openHuaweiLaunchSettings(context: Context) {
    val candidates = listOf(
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"),
    )
    for (component in candidates) {
        if (start(context, Intent().setComponent(component))) return
    }
    start(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
}

private fun openAppNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    start(context, intent)
}

private fun start(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
} catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }

internal fun deviceName(): String {
    val maker = Build.MANUFACTURER.replaceFirstChar { it.titlecase(Locale.ROOT) }
    return if (Build.MODEL.startsWith(Build.MANUFACTURER, true)) Build.MODEL else "$maker ${Build.MODEL}"
}

internal fun appVersion(context: Context): String = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()

/**
 * Lasso → Create task: reads the selected handwriting, finds a deadline in it and opens the quick sheet with the
 * notebook, page, time and device filled in. The handwriting preview is drawn while the sheet is open and removed if
 * nothing is saved.
 */
@Composable
internal fun TaskCaptureSheet(notebookId: String, notebookTitle: String, pageId: String, pageNumber: Int, strokes: List<InkStroke>, pageShape: Float,
                              host: TasksHost, onDone: () -> Unit) {
    val context = LocalContext.current
    val store = remember { NexoTasks.get(context) }
    val now = remember { System.currentTimeMillis() }
    val box = remember(strokes) { TaskInk.bounds(strokes) ?: floatArrayOf(0f, 0f, 0f, 0f) }
    val defaultProject = remember {
        val tasks = store.tasks.value
        tasks.filter { it.origin?.notebookId == notebookId && it.projectId != null }.maxByOrNull { it.createdAt }?.projectId
            ?: store.projects.value.firstOrNull { it.name.equals(notebookTitle.trim(), ignoreCase = true) }?.id
    }
    var reading by remember { mutableStateOf(true) }
    var readTitle by remember { mutableStateOf<String?>(null) }
    var suggestion by remember { mutableStateOf<Pair<Long, Boolean>?>(null) }
    var written by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("") }
    val draft = remember {
        NexoTask(newTaskId(), "", projectId = defaultProject, createdAt = now, device = deviceName(), appVersion = appVersion(context), timeZone = TimeZone.getDefault().id)
    }
    LaunchedEffect(Unit) {
        TaskInk.save(context, draft.id, strokes, pageShape)
        try {
            language = HandwritingRecognizer.language(context)
            val text = HandwritingRecognizer.recognizeLines(strokes, language, pageShape).firstOrNull().orEmpty().replace('\n', ' ').trim()
            written = text
            val clock = LocalClock(TaskReminders.zone)
            val read = DueDateReader.read(text, clock.day(now), clock.minuteOfDay(now))
            readTitle = read.title
            read.due?.let { suggestion = clock.at(it.day, it.minute ?: (23 * 60 + 59)) to (it.minute != null) }
        } catch (error: CancellationException) { throw error } catch (_: Exception) {
            // No model and no network, or nothing readable: the user types the title.
        } finally { reading = false }
    }
    val dateLine = remember(now) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault()).format(Date(now)) }
    val pageLabel = androidx.compose.ui.res.stringResource(R.string.nexo_tasks_n_page, notebookTitle, pageNumber)
    val origin = TaskOrigin(notebookId, notebookTitle, pageId, pageNumber, strokes.map { it.id }, box[0], box[1], box[2], box[3], written, language)
    QuickTaskSheet(store, host, draft.copy(origin = origin), listOf(pageLabel, dateLine, draft.device), reading, readTitle, suggestion) { saved ->
        if (!saved) TaskInk.delete(context, draft.id)
        onDone()
    }
}
