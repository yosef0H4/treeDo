package com.todo.di

import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.todo.db.TodoDatabase
import java.io.File
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

fun androidModule() = module {
    single {
        runCatching {
            TodoDatabase(AndroidSqliteDriver(TodoDatabase.Schema, androidContext(), "todo.db"))
        }.getOrElse {
            androidContext().deleteDatabase("todo.db")
            TodoDatabase(AndroidSqliteDriver(TodoDatabase.Schema, androidContext(), "todo.db"))
        }
    }
}
