package com.todo.di

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import org.koin.dsl.module
import java.io.File

fun desktopModule(dbPath: String = "${System.getProperty("user.home")}/.todo/todo.db") = module {
    single {
        val file = File(dbPath)
        file.parentFile?.mkdirs()
        val isNew = !file.exists()
        val driver = JdbcSqliteDriver("jdbc:sqlite:$dbPath")
        if (isNew) {
            TodoDatabase.Schema.create(driver)
        }
        TodoDatabase(driver)
    }
}
