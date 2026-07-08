package com.todo

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.cash.turbine.test
import com.todo.db.TodoDatabase
import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RepositoryTest {

    private fun makeRepo(): TodoRepository {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        TodoDatabase.Schema.create(driver)
        return TodoRepository(TodoDatabase(driver))
    }

    @Test
    fun `upsert and observe`() = runTest {
        val repo = makeRepo()
        val item = TodoItem(id = "1", title = "Buy milk", createdAt = 1000L, updatedAt = 1000L)
        repo.upsert(item)
        repo.observeAll().test {
            val list = awaitItem()
            assertEquals(1, list.size)
            assertEquals("Buy milk", list[0].title)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `softDelete marks tombstone`() = runTest {
        val repo = makeRepo()
        val item = TodoItem(id = "2", title = "Task", createdAt = 1000L, updatedAt = 1000L)
        repo.upsert(item)
        repo.softDelete("2", 2000L)
        repo.observeAll().test {
            assertTrue(awaitItem().isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `pendingSync returns items without syncedAt`() = runTest {
        val repo = makeRepo()
        repo.upsert(TodoItem(id = "3", title = "Sync me", createdAt = 1000L, updatedAt = 1000L))
        repo.upsert(TodoItem(id = "4", title = "Already synced", createdAt = 1000L, updatedAt = 1000L, syncedAt = 1000L))
        val pending = repo.pendingSync()
        assertEquals(1, pending.size)
        assertEquals("3", pending[0].id)
    }

    @Test
    fun `sync cursor persists`() = runTest {
        val repo = makeRepo()
        assertNull(repo.getSyncCursor())
        repo.setSyncCursor(42000L)
        assertEquals(42000L, repo.getSyncCursor())
    }

    @Test
    fun `lww upsert keeps newer updatedAt`() = runTest {
        val repo = makeRepo()
        val v1 = TodoItem(id = "5", title = "Old", createdAt = 1000L, updatedAt = 1000L)
        val v2 = TodoItem(id = "5", title = "New", createdAt = 1000L, updatedAt = 2000L)
        repo.upsert(v1)
        repo.upsert(v2)
        val item = repo.getById("5")
        assertEquals("New", item?.title)
    }
}
