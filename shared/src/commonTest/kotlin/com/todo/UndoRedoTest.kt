package com.todo

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import com.todo.model.Rank
import com.todo.model.RankingProfile
import com.todo.model.RankingSystem
import com.todo.model.TaskTree
import com.todo.repository.TodoRepository
import com.todo.viewmodel.UndoManager
import com.todo.viewmodel.UndoSnapshot
import com.todo.viewmodel.contentEquals
import com.todo.viewmodel.restoreSnapshot
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UndoRedoTest {
    private fun newRepo(): TodoRepository {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        TodoDatabase.Schema.create(driver)
        return TodoRepository(TodoDatabase(driver))
    }

    private suspend fun TodoRepository.snapshot(label: String = "test") =
        UndoSnapshot(label, getAllItems(), getProfile())

    @Test
    fun undoOfAddSoftDeletesTheNewRowAndRedoRestoresIt() = runTest {
        val repo = newRepo()
        repo.ensureDayRoot()
        val before = repo.snapshot()

        repo.upsert(testTask(id = "new-task", dueAt = 99_999_999_999))
        assertNotNull(repo.getAllItems().firstOrNull { it.id == "new-task" && !it.deleted })
        val afterAdd = repo.snapshot()

        restoreSnapshot(repo, before, now = 5_000)
        val undone = repo.getAllItems().first { it.id == "new-task" }
        assertTrue(undone.deleted, "added row must be soft-deleted, not hard-deleted")
        assertEquals(5_000, undone.updatedAt)
        assertNull(undone.syncedAt)

        restoreSnapshot(repo, afterAdd, now = 6_000)
        val redone = repo.getAllItems().first { it.id == "new-task" }
        assertFalse(redone.deleted)
        assertEquals(6_000, redone.updatedAt)
    }

    @Test
    fun undoOfDeleteRestoresWholeSubtree() = runTest {
        val repo = newRepo()
        repo.ensureDayRoot()
        repo.upsert(testTask(id = "folder").copy(kind = com.todo.model.NodeKind.TASK_FOLDER, nextDueAt = null))
        repo.upsert(testTask(id = "child", parentId = "folder", dueAt = 99_999_999_999))
        val before = repo.snapshot()

        repo.softDeleteSubtree("folder", now = 2_000)
        assertTrue(repo.getAllItems().first { it.id == "child" }.deleted)

        restoreSnapshot(repo, before, now = 3_000)
        val items = repo.getAllItems()
        assertFalse(items.first { it.id == "folder" }.deleted)
        assertFalse(items.first { it.id == "child" }.deleted)
    }

    @Test
    fun undoOfCompletionRestoresDueDateOutcomeAndProfile() = runTest {
        val repo = newRepo()
        repo.ensureDayRoot()
        repo.upsert(testTask(id = "t", dueAt = 99_999_999_999))
        repo.setProfile(RankingProfile(Rank.SILVER, 500, updatedAt = 10))
        val before = repo.snapshot()
        val original = repo.getAllItems().first { it.id == "t" }

        // Simulate markSuccess: outcome resolution + MMR gain.
        val now = 50_000L
        val items = TaskTree.ensureRoots(repo.getAllItems(), now)
        repo.setProfile(RankingSystem.applyOutcome(repo.getProfile(), 300, RankingSystem.OutcomeType.SUCCESS).copy(updatedAt = now))
        repo.replaceAll(TaskTree.recompute(TaskTree.resolveLeafOutcome(items, "t", now), now))
        val completed = repo.getAllItems().first { it.id == "t" }
        assertNotNull(completed.lastOutcomeAt)

        val restoredProfile = restoreSnapshot(repo, before, now = 60_000)
        val undone = repo.getAllItems().first { it.id == "t" }
        assertEquals(original.nextDueAt, undone.nextDueAt)
        assertNull(undone.lastOutcomeAt)
        assertNotNull(restoredProfile, "MMR change must be reverted")
        assertEquals(500, repo.getProfile().rankMmr)
        assertEquals(Rank.SILVER, repo.getProfile().rank)
        assertEquals(60_000, repo.getProfile().updatedAt, "profile.updatedAt must be bumped so LWW propagates the revert")
    }

    @Test
    fun undoDoesNotRewriteRowsTheSnapshotAgreesWith() = runTest {
        val repo = newRepo()
        repo.ensureDayRoot()
        repo.upsert(testTask(id = "a", dueAt = 99_999_999_999))
        repo.upsert(testTask(id = "b", dueAt = 99_999_999_998))
        val before = repo.snapshot()

        repo.upsert(repo.getById("a")!!.copy(title = "a-edited", updatedAt = 2_000))
        val untouchedB = repo.getById("b")!!

        restoreSnapshot(repo, before, now = 3_000)
        assertEquals(untouchedB.updatedAt, repo.getById("b")!!.updatedAt, "b must not be rewritten by the undo")
        assertEquals(3_000, repo.getById("a")!!.updatedAt)
    }

    @Test
    fun restoredRowsArePendingSyncWithFreshTimestamps() = runTest {
        val repo = newRepo()
        repo.ensureDayRoot()
        repo.upsert(testTask(id = "t", dueAt = 99_999_999_999))
        // Pretend everything is synced.
        repo.getAllItems().forEach { repo.markSynced(it.id, 1_500) }
        val before = repo.snapshot()

        repo.upsert(repo.getById("t")!!.copy(title = "edited", updatedAt = 2_000))
        restoreSnapshot(repo, before, now = 9_000)

        val restored = repo.getById("t")!!
        assertEquals(9_000, restored.updatedAt, "restored row must out-timestamp the undone edit for LWW")
        assertNull(restored.syncedAt)
        assertTrue(repo.pendingSync().any { it.id == "t" }, "the undo must be queued for push")
    }

    @Test
    fun contentEqualsIgnoresSyncBookkeeping() {
        val item = testTask(id = "x")
        assertTrue(item.contentEquals(item.copy(updatedAt = 999, syncedAt = 123)))
        assertFalse(item.contentEquals(item.copy(title = "changed")))
    }

    @Test
    fun markSyncedOnlyChangesProduceEmptyUndoDiff() = runTest {
        val repo = newRepo()
        repo.ensureDayRoot()
        repo.upsert(testTask(id = "t", dueAt = 99_999_999_999))
        val before = repo.snapshot()

        repo.getAllItems().forEach { repo.markSynced(it.id, 5_000) }
        restoreSnapshot(repo, before, now = 9_000)
        assertEquals(5_000, repo.getById("t")!!.syncedAt, "markSynced-only drift must not be rewritten by undo")
    }

    @Test
    fun undoManagerStackSemantics() {
        val manager = UndoManager(cap = 2)
        val s1 = UndoSnapshot("1", emptyList(), RankingProfile(updatedAt = 1))
        val s2 = UndoSnapshot("2", emptyList(), RankingProfile(updatedAt = 2))
        val s3 = UndoSnapshot("3", emptyList(), RankingProfile(updatedAt = 3))
        val current = UndoSnapshot("now", emptyList(), RankingProfile(updatedAt = 9))

        assertNull(manager.popUndo(current), "empty stack no-ops")
        assertFalse(manager.canUndo.value)

        manager.record(s1)
        manager.record(s2)
        manager.record(s3) // cap 2: s1 evicted
        assertTrue(manager.canUndo.value)

        assertEquals("3", manager.popUndo(current)?.label)
        assertTrue(manager.canRedo.value)
        // Redo pushes the passed-in pre-redo state back onto the undo stack.
        assertEquals("now", manager.popRedo(current)?.label)

        assertEquals("now", manager.popUndo(current)?.label)
        assertEquals("2", manager.popUndo(current)?.label)
        assertNull(manager.popUndo(current), "s1 must have been evicted by the cap")

        // A new recording clears redo.
        assertTrue(manager.canRedo.value)
        manager.record(s1)
        assertFalse(manager.canRedo.value)
    }
}
