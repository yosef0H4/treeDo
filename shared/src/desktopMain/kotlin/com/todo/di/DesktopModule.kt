package com.todo.di

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import java.io.File
import java.sql.DriverManager
import org.koin.dsl.module

fun desktopModule(dbPath: String = desktopDbPath()) = module {
    single {
        val file = File(dbPath)
        file.parentFile?.mkdirs()
        if (file.exists() && !hasSupportedSchema(dbPath)) {
            file.delete()
        }
        val isNew = !file.exists()
        val driver = JdbcSqliteDriver("jdbc:sqlite:$dbPath")
        if (isNew) TodoDatabase.Schema.create(driver)
        TodoDatabase(driver)
    }
}

private fun hasSupportedSchema(dbPath: String): Boolean {
    val url = "jdbc:sqlite:$dbPath"
    return runCatching {
        DriverManager.getConnection(url).use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("PRAGMA table_info(TodoItem)").use { resultSet ->
                    buildSet {
                        while (resultSet.next()) {
                            add(resultSet.getString("name"))
                        }
                    }.containsAll(
                        setOf(
                            "id",
                            "parentId",
                            "title",
                            "kind",
                            "explicitScheduledTimeMinutes",
                            "effectiveScheduledTimeMinutes",
                            "nextDueAt",
                            "explicitRarity",
                            "effectiveRarity",
                            "isExpanded",
                            "deleted",
                            "createdAt",
                            "updatedAt",
                            "syncedAt",
                        ),
                    )
                }
            }
        }
    }.getOrDefault(false)
}

private fun desktopDbPath(): String =
    System.getenv("TODO_DESKTOP_DB_PATH")?.takeIf { it.isNotBlank() }
        ?: "${System.getProperty("user.home")}/.todo/todo.db"
