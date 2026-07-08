package com.todo

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class RepositoryTest {
    private fun repo(): TodoRepository {
        val driver: SqlDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        TodoDatabase.Schema.create(driver)
        return TodoRepository(TodoDatabase(driver))
    }

    @Test
    fun observeAndSortByDueTime() = runTest {
        val repo = repo()
        repo.upsert(TodoItem(id = "b", title = "B", scheduledTimeMinutes = 600, nextDueAt = 2000, createdAt = 1, updatedAt = 1))
        repo.upsert(TodoItem(id = "a", title = "A", scheduledTimeMinutes = 300, nextDueAt = 1000, createdAt = 1, updatedAt = 1))
        val items = repo.getAllItems()
        assertEquals(listOf("a", "b"), items.map { it.id })
    }
}
