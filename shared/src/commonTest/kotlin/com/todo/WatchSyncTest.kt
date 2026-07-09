package com.todo

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import com.todo.model.TaskRarity
import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import com.todo.sync.WatchActionHandler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class WatchSyncTest {
    @Test
    fun watchFailAdvancesLocallyAndSendsCommand() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        TodoDatabase.Schema.create(driver)
        val repo = TodoRepository(TodoDatabase(driver))
        val sender = FakeWatchCommandSender()
        val handler = WatchActionHandler(repo, sender)
        repo.upsert(TodoItem(id = "a", title = "Task", scheduledTimeMinutes = 120, nextDueAt = 2_000, rarity = TaskRarity.EPIC, createdAt = 1, updatedAt = 1))

        handler.markFail(repo.getById("a")!!)

        assertEquals(listOf("a"), sender.failures)
        assertTrue(repo.getById("a")!!.nextDueAt > 2_000L)
        assertEquals(0, repo.getProfile().rankMmr)
    }
}
