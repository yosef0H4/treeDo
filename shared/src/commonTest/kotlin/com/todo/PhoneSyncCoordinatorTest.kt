package com.todo

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import com.todo.sync.PhoneSyncCoordinator
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PhoneSyncCoordinatorTest {

    private fun makeRepo(): TodoRepository {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        TodoDatabase.Schema.create(driver)
        return TodoRepository(TodoDatabase(driver))
    }

    private fun makeCoordinator(
        repo: TodoRepository,
        fakeSyncer: FakeSyncEngine = FakeSyncEngine(),
        fakePusher: FakeWearDataPusher = FakeWearDataPusher(),
    ) = Triple(fakeSyncer, fakePusher, PhoneSyncCoordinator(fakeSyncer, repo, fakePusher))

    @Test
    fun `syncAll calls server sync then pushes all items to watch`() = runTest {
        val repo = makeRepo()
        val now = 1000L
        repo.upsert(TodoItem(id = "1", title = "Task A", createdAt = now, updatedAt = now))
        repo.upsert(TodoItem(id = "2", title = "Task B", createdAt = now, updatedAt = now))

        val (fakeSyncer, fakePusher, coordinator) = makeCoordinator(repo)
        coordinator.syncAll()

        assertEquals(1, fakeSyncer.syncCallCount, "server sync should be called once")
        assertEquals(1, fakePusher.pushes.size, "one push to watch after sync")
        assertEquals(2, fakePusher.pushes[0].size, "both items pushed")
    }

    @Test
    fun `pushToWatch pushes current item list without server sync`() = runTest {
        val repo = makeRepo()
        val now = 1000L
        repo.upsert(TodoItem(id = "x", title = "Only item", createdAt = now, updatedAt = now))

        val (fakeSyncer, fakePusher, coordinator) = makeCoordinator(repo)
        coordinator.pushToWatch()

        assertEquals(0, fakeSyncer.syncCallCount, "no server sync for pushToWatch")
        assertEquals(1, fakePusher.pushes.size)
        assertEquals("Only item", fakePusher.pushes[0][0].title)
    }

    @Test
    fun `handleWatchToggle flips done and pushes updated list`() = runTest {
        val repo = makeRepo()
        val now = 1000L
        repo.upsert(TodoItem(id = "t", title = "Toggle me", done = false, createdAt = now, updatedAt = now))

        val (_, fakePusher, coordinator) = makeCoordinator(repo)
        coordinator.handleWatchToggle("t")

        val updated = repo.getById("t")
        assertNotNull(updated)
        assertTrue(updated.done, "item should be marked done")
        assertEquals(1, fakePusher.pushes.size, "list pushed to watch after toggle")
        assertTrue(fakePusher.pushes[0].first { it.id == "t" }.done)
    }

    @Test
    fun `handleWatchToggle on unknown id is a no-op`() = runTest {
        val repo = makeRepo()
        val (_, fakePusher, coordinator) = makeCoordinator(repo)
        coordinator.handleWatchToggle("does-not-exist") // should not throw
        assertEquals(0, fakePusher.pushes.size)
    }

    @Test
    fun `handleWatchToggle toggles done back to false`() = runTest {
        val repo = makeRepo()
        val now = 1000L
        repo.upsert(TodoItem(id = "d", title = "Already done", done = true, createdAt = now, updatedAt = now))

        val (_, _, coordinator) = makeCoordinator(repo)
        coordinator.handleWatchToggle("d")

        val updated = repo.getById("d")
        assertEquals(false, updated?.done, "second toggle should uncheck")
    }

    @Test
    fun `deleted items are included in watch push so tombstones propagate`() = runTest {
        val repo = makeRepo()
        val now = 1000L
        repo.upsert(TodoItem(id = "del", title = "To delete", createdAt = now, updatedAt = now))
        repo.softDelete("del", now + 10)

        val (_, fakePusher, coordinator) = makeCoordinator(repo)
        coordinator.pushToWatch()

        val pushed = fakePusher.pushes[0]
        val deletedItem = pushed.firstOrNull { it.id == "del" }
        assertNotNull(deletedItem, "deleted item must be in push so watch removes it")
        assertTrue(deletedItem.deleted)
    }
}
