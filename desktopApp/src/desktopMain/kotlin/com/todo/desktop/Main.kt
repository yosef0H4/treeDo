package com.todo.desktop

import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.todo.di.desktopModule
import com.todo.di.sharedModule
import com.todo.viewmodel.TodoListViewModel
import org.koin.compose.KoinApplication
import org.koin.compose.koinInject

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Todo") {
        KoinApplication(application = {
            modules(desktopModule(), sharedModule("http://localhost:8080"))
        }) {
            val viewModel = koinInject<TodoListViewModel>()
            TodoApp(viewModel)
        }
    }
}
