package com.todo.di

import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.todo.db.TodoDatabase
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

fun androidModule() = module {
    single {
        val driver = AndroidSqliteDriver(TodoDatabase.Schema, androidContext(), "todo.db")
        TodoDatabase(driver)
    }
}
