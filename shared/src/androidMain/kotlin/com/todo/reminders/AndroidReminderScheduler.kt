package com.todo.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import com.todo.model.TaskReminders
import com.todo.model.TodoItem
import com.todo.repository.TodoStore
import com.todo.widget.TaskWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.time.Clock
import org.koin.core.context.GlobalContext
import java.util.concurrent.ConcurrentHashMap

// v2: channel sound is immutable after creation, so the custom reminder sound needs a new id.
private const val CHANNEL_ID = "task_reminders_v2"
private const val LEGACY_CHANNEL_ID = "task_reminders"
private const val ACTION_REMINDER = "com.todo.REMINDER"

/** Local alarms survive process death; reconciliation replaces the previous in-memory plan. */
class AndroidReminderScheduler(private val context: Context) : ReminderScheduler {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val scheduled = ConcurrentHashMap.newKeySet<String>()

    override suspend fun reconcile(items: List<TodoItem>, now: Long) {
        val events = ReminderPlanner.events(items, now)
        val taskTitles = items.associate { it.id to it.title }
        val nextKeys = events.mapTo(mutableSetOf()) { it.key }
        (scheduled - nextKeys).forEach(::cancel)
        events.filter { scheduled.add(it.key) }.forEach { event ->
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_REMINDER
                putExtra("key", event.key)
                putExtra("task_id", event.taskId)
                putExtra("due_at", event.dueAt)
                putExtra("trigger_at", event.triggerAt)
                putExtra("title", taskTitles[event.taskId].orEmpty())
                putExtra("minutes", event.minutesBefore ?: 0)
                putExtra("deadline", event.kind == ReminderKind.DEADLINE)
            }
            val pending = PendingIntent.getBroadcast(context, event.key.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, event.triggerAt, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, event.triggerAt, pending)
            }
        }
    }

    override suspend fun requestPermissionsOnLaunch() = Unit

    private fun cancel(key: String) {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMINDER)
        val pending = PendingIntent.getBroadcast(context, key.hashCode(), intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        pending?.let(alarmManager::cancel)
        scheduled.remove(key)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val taskId = intent.getStringExtra("task_id") ?: return@launch
                val dueAt = intent.getLongExtra("due_at", Long.MIN_VALUE)
                val triggerAt = intent.getLongExtra("trigger_at", Long.MIN_VALUE)
                val now = Clock.System.now().toEpochMilliseconds()
                val current = GlobalContext.get().get<TodoStore>().getById(taskId)
                // Alarms may be delivered a little late. Never use equality for time: accept a
                // reached trigger, but only while this exact task occurrence is still current.
                if (current?.nextDueAt != dueAt || now < triggerAt) return@launch
                val deadline = intent.getBooleanExtra("deadline", false)
                // A late advance reminder is noise once its deadline has passed.
                if (!deadline && now >= dueAt) return@launch
                showNotification(context, intent)
                GlobalContext.get().get<TaskWidgetUpdater>().refresh()
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(context: Context, intent: Intent) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Task reminders", NotificationManager.IMPORTANCE_HIGH)
            // The bundled reminder chime lives in the app module's res/raw; resolve it by name so
            // this shared code needs no compile-time R reference.
            channel.setSound(
                Uri.parse("android.resource://${context.packageName}/raw/reminder"),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build(),
            )
            manager.createNotificationChannel(channel)
            manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
        }
        val deadline = intent.getBooleanExtra("deadline", false)
        val minutes = intent.getIntExtra("minutes", 0)
        val title = intent.getStringExtra("title").orEmpty()
        val text = if (deadline) "Deadline reached — points lost" else "${TaskReminders.format(minutes)} left"
        val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { launchIntent ->
            PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        val notificationBuilder = android.app.Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title.ifBlank { "Task reminder" })
            .setContentText(text)
            .setAutoCancel(true)
        openApp?.let(notificationBuilder::setContentIntent)
        val notification = notificationBuilder.build()
        manager.notify(intent.getStringExtra("key").orEmpty().hashCode(), notification)
    }
}
