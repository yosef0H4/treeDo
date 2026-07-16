package com.todo.reminders

import com.todo.model.TaskReminders
import com.todo.model.TodoItem
import com.todo.sound.SoundEffects
import com.todo.sound.SoundId
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import java.util.Timer
import java.util.TimerTask

/** JVM fallback used by both desktop GUI and TUI; native launch agents can invoke this same delivery path. */
class DesktopReminderScheduler(private val soundEffects: SoundEffects? = null) : ReminderScheduler {
    private val timer = Timer("todo-reminders", true)
    private val tasks = mutableMapOf<String, TimerTask>()
    private val trayIcon: TrayIcon? = runCatching {
        if (!SystemTray.isSupported()) return@runCatching null
        TrayIcon(BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB), "treeDo").also {
            it.isImageAutoSize = true
            SystemTray.getSystemTray().add(it)
        }
    }.getOrNull()

    override suspend fun reconcile(items: List<TodoItem>, now: Long) {
        val titles = items.associate { it.id to it.title }
        val events = ReminderPlanner.events(items, now)
        val keys = events.mapTo(mutableSetOf()) { it.key }
        (tasks.keys - keys).toList().forEach { key -> tasks.remove(key)?.cancel() }
        events.forEach { event ->
            if (tasks.containsKey(event.key)) return@forEach
            val task = object : TimerTask() {
                override fun run() {
                    val text = if (event.kind == ReminderKind.DEADLINE) "Deadline reached — points lost" else "${TaskReminders.format(event.minutesBefore ?: 0)} left"
                    trayIcon?.displayMessage(titles[event.taskId] ?: "Task reminder", text, TrayIcon.MessageType.WARNING)
                    soundEffects?.play(SoundId.REMINDER)
                    tasks.remove(event.key)
                }
            }
            tasks[event.key] = task
            timer.schedule(task, (event.triggerAt - now).coerceAtLeast(0L))
        }
    }

    override suspend fun requestPermissionsOnLaunch() = Unit
}
