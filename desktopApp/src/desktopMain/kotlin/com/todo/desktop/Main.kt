package com.todo.desktop

import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.todo.di.desktopModule
import com.todo.di.sharedModule
import com.todo.viewmodel.ScreenMode
import com.todo.viewmodel.TodoListViewModel
import org.koin.compose.KoinApplication
import org.koin.compose.koinInject
import org.koin.dsl.koinConfiguration

fun main() = application {
    val initialMode = when (System.getenv("TODO_DESKTOP_START_MODE")?.lowercase()) {
        "editor" -> ScreenMode.EDITOR
        "main" -> ScreenMode.MAIN
        else -> null
    }

    Window(onCloseRequest = ::exitApplication, title = "Todo") {
        KoinApplication(configuration = koinConfiguration {
            modules(desktopModule(), sharedModule("http://localhost:8080"))
        }) {
            val viewModel = koinInject<TodoListViewModel>()
            TodoApp(viewModel, initialMode = initialMode)
        }
    }
}
