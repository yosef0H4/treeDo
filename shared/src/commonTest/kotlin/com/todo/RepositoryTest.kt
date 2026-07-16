package com.todo

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import com.todo.model.Rank
import com.todo.model.AppSettings
import com.todo.model.NodeKind
import com.todo.model.RankingProfile
import com.todo.model.TaskRarity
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
        repo.ensureDayRoot()
        repo.upsert(testTask(id = "a", title = "A", time = 300, dueAt = 1000, rarity = TaskRarity.EPIC))
        repo.setProfile(RankingProfile(rank = Rank.GOLD, rankMmr = 3456, updatedAt = 99))
        repo.setSettings(AppSettings(rankTargetMmr = 9000, updatedAt = 101))
        assertEquals(TaskRarity.EPIC, repo.getById("a")?.effectiveRarity)
        assertEquals(Rank.GOLD, repo.getProfile().rank)
        assertEquals(3456, repo.getProfile().rankMmr)
        assertEquals(9000, repo.getSettings().rankTargetMmr)
    }

    @Test
    fun roundTripsSoundSettings() = runTest {
        val repo = repo()
        assertEquals(true, repo.getSettings().soundEnabled)
        repo.setSettings(AppSettings(soundEnabled = false, soundVolume = 0.25f, updatedAt = 7))
        assertEquals(false, repo.getSettings().soundEnabled)
        assertEquals(0.25f, repo.getSettings().soundVolume)
    }

    @Test
    fun roundTripsRotatingFolderState() = runTest {
        val repo = repo()
        val rotating = testTask(id = "rotation", title = "Workout", time = 300, dueAt = 2_000)
            .copy(
                kind = NodeKind.ROTATING_FOLDER,
                sortPosition = 3,
                rotationCurrentChildId = "leg-day",
                rotationCycleStartedAt = 1_000,
                rotationAvailableAt = 2_000,
                lastOutcomeAt = 1_500,
                lastRotationCompletedAt = 1_600,
            )

        repo.replaceAll(listOf(rotating))

        assertEquals(rotating, repo.getById(rotating.id))
    }
}
