package com.todo

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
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
        repo.ensureDayRoot()
        repo.upsert(testTask(id = "a", title = "Task", time = 120, dueAt = 2_000))

        handler.markFail(repo.getById("a")!!)

        assertEquals(listOf("a"), sender.failures)
        assertTrue((repo.getById("a")!!.nextDueAt ?: 0L) > 2_000L)
        assertEquals(0, repo.getProfile().rankMmr)
    }
}
