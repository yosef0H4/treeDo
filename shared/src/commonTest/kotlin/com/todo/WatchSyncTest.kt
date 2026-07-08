package com.todo

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import com.todo.sync.WatchActionHandler
import com.todo.sync.WatchDataReceiver
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WatchSyncTest {

    private fun makeRepo(): TodoRepository {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        TodoDatabase.Schema.create(driver)
        return TodoRepository(TodoDatabase(driver))
    }

    // --- WatchDataReceiver tests ---

    @Test
    fun `applyItems stores received items in watch local DB`() = runTest {
        val repo = makeRepo()
        val receiver = WatchDataReceiver(repo)
        val now = 1000L
        val items = listOf(
            TodoItem(id = "w1", title = "Watch item 1", createdAt = now, updatedAt = now),
            TodoItem(id = "w2", title = "Watch item 2", createdAt = now, updatedAt = now),
        )

        receiver.applyItems(items)

        assertNotNull(repo.getById("w1"))
        assertNotNull(repo.getById("w2"))
    }

    @Test
    fun `applyItems overwrites older local item with newer phone version`() = runTest {
        val repo = makeRepo()
        val receiver = WatchDataReceiver(repo)

        repo.upsert(TodoItem(id = "conflict", title = "Old local", createdAt = 100L, updatedAt = 100L))
        receiver.applyItems(listOf(
            TodoItem(id = "conflict", title = "Newer from phone", createdAt = 100L, updatedAt = 200L)
        ))

        // applyItems always upserts (phone is authoritative source for watch)
        assertEquals("Newer from phone", repo.getById("conflict")?.title)
    }

    @Test
    fun `applyItems with empty list is a no-op`() = runTest {
        val repo = makeRepo()
        val receiver = WatchDataReceiver(repo)
        receiver.applyItems(emptyList()) // should not throw
    }

    @Test
    fun `applyItems propagates tombstone so watch hides deleted item`() = runTest {
        val repo = makeRepo()
        repo.upsert(TodoItem(id = "gone", title = "Will be deleted", createdAt = 100L, updatedAt = 100L))

        val receiver = WatchDataReceiver(repo)
        receiver.applyItems(listOf(
            TodoItem(id = "gone", title = "Will be deleted", deleted = true, createdAt = 100L, updatedAt = 200L)
        ))

        val item = repo.getById("gone")
        assertNotNull(item)
        assertTrue(item.deleted)
    }

    // --- WatchActionHandler tests ---

    @Test
    fun `toggleDone marks item done locally and sends toggle to phone`() = runTest {
        val repo = makeRepo()
        val sender = FakeWatchCommandSender()
        val handler = WatchActionHandler(repo, sender)

        val now = 1000L
        val item = TodoItem(id = "act1", title = "Action item", done = false, createdAt = now, updatedAt = now)
        repo.upsert(item)

        handler.toggleDone(item)

        assertTrue(repo.getById("act1")?.done == true, "local DB updated immediately")
        assertEquals(listOf("act1"), sender.sentToggles, "toggle command sent to phone")
    }

    @Test
    fun `toggleDone sends correct itemId for multiple items`() = runTest {
        val repo = makeRepo()
        val sender = FakeWatchCommandSender()
        val handler = WatchActionHandler(repo, sender)
        val now = 1000L

        val a = TodoItem(id = "a", title = "A", createdAt = now, updatedAt = now)
        val b = TodoItem(id = "b", title = "B", createdAt = now, updatedAt = now)
        repo.upsert(a); repo.upsert(b)

        handler.toggleDone(b)

        assertEquals("b", sender.sentToggles.single())
    }

    // --- Full watch round-trip: phone pushes, watch applies, watch toggles, phone handles ---

    @Test
    fun `full round trip phone-to-watch and watch-to-phone`() = runTest {
        val phoneRepo = makeRepo()
        val watchRepo = makeRepo()
        val fakePusher = FakeWearDataPusher()
        val fakeSender = FakeWatchCommandSender()
        val coordinator = com.todo.sync.PhoneSyncCoordinator(FakeSyncEngine(), phoneRepo, fakePusher)
        val receiver = WatchDataReceiver(watchRepo)
        val handler = WatchActionHandler(watchRepo, fakeSender)

        // 1. Phone has a task; pushes it to watch
        val now = 1000L
        phoneRepo.upsert(TodoItem(id = "rt", title = "Round trip task", createdAt = now, updatedAt = now))
        coordinator.pushToWatch()

        // 2. Watch receives the push
        receiver.applyItems(fakePusher.pushes.last())
        assertNotNull(watchRepo.getById("rt"), "watch should have the item")

        // 3. User toggles on watch
        val watchItem = watchRepo.getById("rt")!!
        handler.toggleDone(watchItem)
        assertTrue(watchRepo.getById("rt")?.done == true, "watch local DB updated immediately")
        assertEquals("rt", fakeSender.sentToggles.single(), "toggle id sent to phone")

        // 4. Phone handles the toggle command
        coordinator.handleWatchToggle(fakeSender.sentToggles.single())
        assertTrue(phoneRepo.getById("rt")?.done == true, "phone local DB updated")

        // 5. Phone pushes updated list back; watch sees done=true
        receiver.applyItems(fakePusher.pushes.last())
        assertTrue(watchRepo.getById("rt")?.done == true, "watch in sync with phone")
    }
}
