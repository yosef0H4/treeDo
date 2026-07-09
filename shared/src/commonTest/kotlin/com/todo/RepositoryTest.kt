package com.todo

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import com.todo.model.Rank
import com.todo.model.AppSettings
import com.todo.model.RankingProfile
import com.todo.model.TaskRarity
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
    fun storesRarityAndProfile() = runTest {
        val repo = repo()
        repo.upsert(TodoItem(id = "a", title = "A", scheduledTimeMinutes = 300, nextDueAt = 1000, rarity = TaskRarity.EPIC, createdAt = 1, updatedAt = 1))
        repo.setProfile(RankingProfile(rank = Rank.GOLD, rankMmr = 3456, updatedAt = 99))
        repo.setSettings(AppSettings(rankTargetMmr = 9000, updatedAt = 101))
        assertEquals(TaskRarity.EPIC, repo.getById("a")?.rarity)
        assertEquals(Rank.GOLD, repo.getProfile().rank)
        assertEquals(3456, repo.getProfile().rankMmr)
        assertEquals(9000, repo.getSettings().rankTargetMmr)
    }
}
