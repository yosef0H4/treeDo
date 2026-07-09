package com.todo.di

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import org.koin.dsl.module
import java.io.File
import java.sql.DriverManager

fun desktopModule(dbPath: String = "${System.getProperty("user.home")}/.todo/todo.db") = module {
    single {
        val file = File(dbPath)
        file.parentFile?.mkdirs()
        if (file.exists() && !hasRecurringTaskSchema(dbPath)) {
            file.delete()
        }
        val isNew = !file.exists()
        val driver = JdbcSqliteDriver("jdbc:sqlite:$dbPath")
        if (isNew) TodoDatabase.Schema.create(driver)
        TodoDatabase(driver)
    }
}

private fun hasRecurringTaskSchema(dbPath: String): Boolean {
    val url = "jdbc:sqlite:$dbPath"
    return runCatching {
        DriverManager.getConnection(url).use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("PRAGMA table_info(TodoItem)").use { resultSet ->
                    buildSet {
                        while (resultSet.next()) {
                            add(resultSet.getString("name"))
                        }
                    }.containsAll(setOf("scheduledTimeMinutes", "nextDueAt", "rarity"))
                }
            }
        }
    }.getOrDefault(false)
}
