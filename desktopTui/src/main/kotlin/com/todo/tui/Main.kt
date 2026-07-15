package com.todo.tui

import androidx.compose.runtime.remember
import com.jakewharton.mosaic.runMosaicMain
import com.todo.di.desktopModule
import com.todo.di.sharedModule
import com.todo.reminders.DesktopReminderScheduler
import com.todo.viewmodel.TodoListViewModel
import org.koin.dsl.koinApplication

private const val ESC = ""
private const val EnterAltScreen = "$ESC[?1049h"
private const val ExitAltScreen = "$ESC[?1049l"

fun main() {
    print(EnterAltScreen)
    System.out.flush()
    Runtime.getRuntime().addShutdownHook(
        Thread {
            print(ExitAltScreen)
            System.out.flush()
        },
    )

    runMosaicMain {
        val koinApp = remember {
            koinApplication {
                modules(
                    sharedModule(
                        baseUrl = "http://localhost:8080",
                        reminderScheduler = DesktopReminderScheduler(),
                    ),
                    desktopModule(),
                )
            }
        }
        val viewModel = remember { koinApp.koin.get<TodoListViewModel>() }
        TodoTuiApp(viewModel)
    }
}
