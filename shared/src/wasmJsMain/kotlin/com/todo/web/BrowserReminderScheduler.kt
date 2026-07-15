package com.todo.web

import com.todo.model.TaskReminders
import com.todo.model.TodoItem
import com.todo.reminders.ReminderKind
import com.todo.reminders.ReminderPlanner
import com.todo.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.js.ExperimentalWasmJsInterop

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun("() => typeof Notification !== 'undefined' && Notification.permission === 'granted'")
private external fun browserNotificationsGranted(): Boolean

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun("() => { if (typeof Notification !== 'undefined' && Notification.permission === 'default') Notification.requestPermission(); }")
private external fun requestBrowserNotifications(): Unit

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun("(title, body) => new Notification(title, { body })")
private external fun showBrowserNotification(title: String, body: String): Unit

/** Browser reminders deliberately exist only while this page is open; no server or push worker is used. */
class BrowserReminderScheduler : ReminderScheduler {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val jobs = mutableMapOf<String, Job>()

    override suspend fun reconcile(items: List<TodoItem>, now: Long) {
        val titles = items.associate { it.id to it.title }
        val events = ReminderPlanner.events(items, now)
        val keys = events.mapTo(mutableSetOf()) { it.key }
        (jobs.keys - keys).toList().forEach { jobs.remove(it)?.cancel() }
        events.forEach { event ->
            if (jobs.containsKey(event.key)) return@forEach
            jobs[event.key] = scope.launch {
                delay((event.triggerAt - Clock.System.now().toEpochMilliseconds()).coerceAtLeast(0L))
                if (browserNotificationsGranted()) {
                    val body = if (event.kind == ReminderKind.DEADLINE) "Deadline reached — points lost" else "${TaskReminders.format(event.minutesBefore ?: 0)} left"
                    showBrowserNotification(titles[event.taskId] ?: "Task reminder", body)
                }
                jobs.remove(event.key)
            }
        }
    }

    override suspend fun requestPermissionsOnLaunch() = requestBrowserNotifications()
}
