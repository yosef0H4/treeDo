package com.todo.desktop

import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import com.todo.desktop.demos.DemoMode
import com.todo.desktop.demos.DemoRoot
import com.todo.di.desktopModule
import com.todo.di.sharedModule
import com.todo.reminders.DesktopReminderScheduler
import com.todo.sound.DesktopSoundPlayer
import com.todo.sound.SoundEffects
import com.todo.viewmodel.ScreenMode
import com.todo.viewmodel.TodoListViewModel
import org.koin.compose.KoinApplication
import org.koin.compose.koinInject
import org.koin.dsl.koinConfiguration

fun main() = application {
    val startMode = System.getenv("TODO_DESKTOP_START_MODE")?.lowercase()
    val initialMode = when (startMode) {
        "editor" -> ScreenMode.EDITOR
        "main" -> ScreenMode.MAIN
        else -> null
    }

    // Redesign preview: TODO_DEMO_VARIANT=1..4 renders a self-contained demo
    // design instead of the real app. Keep the window title "treeDo" so the
    // screenshot harness (scripts/e2e-demos.sh) can find the window.
    val demoVariant = System.getenv("TODO_DEMO_VARIANT")?.toIntOrNull()

    // Demos preview the mobile design, so use a phone-shaped window.
    val windowState = if (demoVariant != null) {
        WindowState(position = WindowPosition(0.dp, 0.dp), size = DpSize(420.dp, 920.dp))
    } else {
        WindowState()
    }

    Window(onCloseRequest = ::exitApplication, title = "treeDo", state = windowState) {
        if (demoVariant != null) {
            val demoMode = if (startMode == "editor") DemoMode.EDITOR else DemoMode.MAIN
            DemoRoot(demoVariant, demoMode)
        } else {
            val soundEffects = remember { SoundEffects(DesktopSoundPlayer()) }
            KoinApplication(configuration = koinConfiguration {
                modules(
                    sharedModule(
                        baseUrl = "http://localhost:8080",
                        reminderScheduler = DesktopReminderScheduler(soundEffects),
                        soundEffects = soundEffects,
                    ),
                    desktopModule(),
                )
            }) {
                val viewModel = koinInject<TodoListViewModel>()
                TodoApp(viewModel, initialMode = initialMode)
            }
        }
    }
}
