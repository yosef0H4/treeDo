package com.todo

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import com.todo.model.Rank
import com.todo.repository.TodoRepository
import com.todo.sync.PhoneSyncCoordinator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class PhoneSyncCoordinatorTest {
    @Test
    fun watchSuccessAdvancesTaskPushesAndUpdatesProfile() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        TodoDatabase.Schema.create(driver)
        val repo = TodoRepository(TodoDatabase(driver))
        val pusher = FakeWearDataPusher()
        val coordinator = PhoneSyncCoordinator(FakeSyncEngine(), repo, pusher)
        repo.ensureDayRoot()
        repo.upsert(testTask(id = "t", title = "Task", time = 60, dueAt = 1_000))

        coordinator.handleWatchSuccess("t")

        assertEquals(1, pusher.pushes.size)
        assertTrue((repo.getById("t")!!.nextDueAt ?: 0L) > 1_000L)
        assertEquals(Rank.SILVER, repo.getProfile().rank)
        assertEquals(0, repo.getProfile().rankMmr)
    }
}
