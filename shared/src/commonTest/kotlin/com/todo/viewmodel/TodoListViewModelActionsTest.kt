package com.todo.viewmodel

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.todo.db.TodoDatabase
import com.todo.model.NodeKind
import com.todo.model.MONTH_ROOT_ID
import com.todo.model.WEEK_ROOT_ID
import com.todo.model.Rank
import com.todo.model.RankingProfile
import com.todo.model.RankingSystem
import com.todo.model.TaskRarity
import com.todo.model.TaskTree
import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import com.todo.sync.Syncer
import com.todo.testTask
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlin.time.Clock

private class FakeSyncer : Syncer {
    override suspend fun sync() {}
}

/**
 * Covers the ViewModel action gap found while promoting the Rail UI: addItem/markSuccess/
 * markSkip/toggleExpanded had no direct test coverage before this. Uses real dispatchers +
 * polling (not runTest's virtual scheduler) because TodoRepository hops onto the real
 * Dispatchers.Default internally, which a virtual TestDispatcher can't fast-forward through.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TodoListViewModelActionsTest {
    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Default)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun repo(): TodoRepository {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        TodoDatabase.Schema.create(driver)
        return TodoRepository(TodoDatabase(driver))
    }

    private suspend fun awaitUntil(timeoutMs: Long = 5_000, condition: suspend () -> Boolean) {
        withTimeout(timeoutMs) {
            while (!condition()) delay(10)
        }
    }

    @Test
    fun addItemPersistsParentIconAndRarity() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }

        vm.addItem("day-root", NodeKind.TASK, "Write proposal", "📝", 9 * 60, TaskRarity.EPIC)
        awaitUntil { repo.getAllItems().any { it.title == "Write proposal" } }

        val created = repo.getAllItems().first { it.title == "Write proposal" }
        assertEquals("📝", created.icon)
        assertEquals("day-root", created.parentId)
        assertEquals(TaskRarity.EPIC, created.explicitRarity)
    }

    @Test
    fun addItemRejectsBlankIcon() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }

        vm.addItem("day-root", NodeKind.TASK, "No icon task", "", null, null)
        delay(200)

        assertTrue(repo.getAllItems().none { it.title == "No icon task" })
    }

    @Test
    fun addItemRejectsBlankTitle() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }

        vm.addItem("day-root", NodeKind.TASK, "   ", "📝", null, null)
        delay(200)

        assertTrue(repo.getAllItems().none { it.icon == "📝" })
    }

    @Test
    fun addItemRejectsNamesThatBreakLocationPaths() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }

        listOf("Work/Client", "Work\\Client", ".", "..").forEach { invalid ->
            vm.addItem("day-root", NodeKind.TASK, invalid, "📌", null, null)
        }
        delay(200)

        assertTrue(repo.getAllItems().none { it.title in setOf("Work/Client", "Work\\Client", ".", "..") })
    }

    @Test
    fun addAndEditRejectDuplicateSiblingNamesAcrossNodeKinds() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }
        repo.upsert(testTask("existing", title = "Planning").copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null))

        vm.addItem("day-root", NodeKind.TASK, " planning ", "📌", null, null)
        repo.upsert(testTask("editable", title = "Other"))
        val editable = repo.getById("editable")!!
        vm.updateItem(editable, editable.parentId, "PLANNING", NodeKind.FOLDER, editable.icon, null, null)
        delay(200)

        assertEquals(1, repo.getAllItems().count { TaskTree.normalizedTitle(it.title) == "planning" })
        assertEquals("Other", repo.getById("editable")?.title)
    }

    @Test
    fun updateItemCanMoveTaskToAnotherCadenceAndUndoIt() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }
        repo.upsert(testTask("weekly-folder", parentId = WEEK_ROOT_ID).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null))
        repo.upsert(testTask("move-me", title = "Move me", dueAt = Clock.System.now().toEpochMilliseconds() + 86_400_000))
        val before = repo.getById("move-me")!!

        vm.updateItem(before, "weekly-folder", before.title, before.kind, before.icon, before.explicitScheduledTimeMinutes, before.explicitRarity)
        awaitUntil { repo.getById("move-me")?.parentId == "weekly-folder" }
        val moved = repo.getById("move-me")!!
        assertTrue(moved.nextDueAt != before.nextDueAt, "moving cadence must recalculate the occurrence deadline")

        vm.undo()
        awaitUntil { repo.getById("move-me")?.parentId == "day-root" }
    }

    @Test
    fun movingTaskReinheritsNewParentAndClearsCadenceSpecificDay() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }
        repo.upsert(testTask("weekly-parent", parentId = WEEK_ROOT_ID, time = 9 * 60, rarity = TaskRarity.EPIC).copy(
            kind = NodeKind.TASK_FOLDER,
            explicitScheduledDay = 4,
            effectiveScheduledDay = 4,
            nextDueAt = null,
        ))
        repo.upsert(testTask("monthly-parent", parentId = MONTH_ROOT_ID, time = 8 * 60, rarity = TaskRarity.UNCOMMON).copy(
            kind = NodeKind.TASK_FOLDER,
            explicitScheduledDay = 12,
            effectiveScheduledDay = 12,
            nextDueAt = null,
        ))
        repo.upsert(testTask("inherited", time = 7 * 60, rarity = TaskRarity.RARE).copy(
            explicitScheduledTimeMinutes = null,
            explicitRarity = null,
            nextDueAt = null,
        ))

        val dailyTask = repo.getById("inherited")!!
        vm.updateItem(dailyTask, "weekly-parent", dailyTask.title, dailyTask.kind, dailyTask.icon, null, null)
        awaitUntil { repo.getById("inherited")?.parentId == "weekly-parent" }
        val weeklyTask = repo.getById("inherited")!!
        assertEquals(null, weeklyTask.explicitScheduledTimeMinutes)
        assertEquals(null, weeklyTask.explicitRarity)
        assertEquals(9 * 60, weeklyTask.effectiveScheduledTimeMinutes)
        assertEquals(TaskRarity.EPIC, weeklyTask.effectiveRarity)
        assertEquals(4, weeklyTask.effectiveScheduledDay)

        vm.updateItem(weeklyTask, "weekly-parent", weeklyTask.title, weeklyTask.kind, weeklyTask.icon, null, null, explicitScheduledDay = 5)
        awaitUntil { repo.getById("inherited")?.explicitScheduledDay == 5 }
        val weeklyTaskWithOwnDay = repo.getById("inherited")!!
        assertEquals(9 * 60, weeklyTaskWithOwnDay.effectiveScheduledTimeMinutes)

        vm.updateItem(weeklyTaskWithOwnDay, "monthly-parent", weeklyTaskWithOwnDay.title, weeklyTaskWithOwnDay.kind, weeklyTaskWithOwnDay.icon, null, null)
        awaitUntil { repo.getById("inherited")?.parentId == "monthly-parent" }
        val monthlyTask = repo.getById("inherited")!!
        assertEquals(null, monthlyTask.explicitScheduledDay)
        assertEquals(12, monthlyTask.effectiveScheduledDay)
        assertEquals(8 * 60, monthlyTask.effectiveScheduledTimeMinutes)
        assertEquals(TaskRarity.UNCOMMON, monthlyTask.effectiveRarity)
    }

    @Test
    fun updateItemRejectsMovingFolderIntoItsDescendant() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }
        repo.upsert(testTask("parent").copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null))
        repo.upsert(testTask("child", parentId = "parent").copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null))
        val parent = repo.getById("parent")!!

        vm.updateItem(parent, "child", parent.title, parent.kind, parent.icon, parent.explicitScheduledTimeMinutes, parent.explicitRarity)
        delay(200)

        assertEquals("day-root", repo.getById("parent")?.parentId)
    }

    @Test
    fun quickAddParentIsPersistedWhenItStillExists() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }
        repo.upsert(testTask("remembered-folder").copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null))

        vm.rememberQuickAddParent("remembered-folder")
        awaitUntil { repo.getLastQuickAddParentId() == "remembered-folder" }

        assertEquals("remembered-folder", repo.getLastQuickAddParentId())
    }

    // Exact point-delta sign/magnitude math (success vs. skip vs. promotion/demotion wrap) is
    // covered directly at the RankingSystem level in RankingSystemTest.kt. This test only proves
    // the ViewModel actions actually route through to a persisted mmr change end-to-end. A mid-
    // range starting rankMmr avoids promotion/demotion wraparound so a plain "did it change" check
    // is meaningful without duplicating the formula assertions.
    @Test
    fun markSuccessAndMarkSkipBothPersistAMmrChange() = runBlocking {
        val repoA = repo()
        val vmA = TodoListViewModel(repoA, FakeSyncer())
        awaitUntil { repoA.getAllItems().isNotEmpty() }
        // A lone task claims the whole 2000-point pool, so GOLD's 4x multiplier is a big swing —
        // start near the bottom of the rank band so success can't overflow into a promotion wrap.
        repoA.setProfile(RankingProfile(rank = Rank.GOLD, rankMmr = 1_000, updatedAt = 0))
        repoA.upsert(testTask(id = "success-task", title = "Success", time = 60, rarity = TaskRarity.RARE))
        val successItem = awaitItem(repoA, "success-task")

        vmA.markSuccess(successItem)
        awaitUntil { repoA.getProfile().rankMmr != 1_000 }
        assertTrue(repoA.getProfile() != RankingProfile(rank = Rank.GOLD, rankMmr = 1_000, updatedAt = 0), "success should persist a ranking outcome")

        val repoB = repo()
        val vmB = TodoListViewModel(repoB, FakeSyncer())
        awaitUntil { repoB.getAllItems().isNotEmpty() }
        repoB.setProfile(RankingProfile(rank = Rank.GOLD, rankMmr = 6_000, updatedAt = 0))
        repoB.upsert(testTask(id = "skip-task", title = "Skip", time = 60, rarity = TaskRarity.RARE))
        val skipItem = awaitItem(repoB, "skip-task")

        vmB.markSkip(skipItem)
        awaitUntil { repoB.getProfile().rankMmr != 6_000 }
        assertTrue(repoB.getProfile() != RankingProfile(rank = Rank.GOLD, rankMmr = 6_000, updatedAt = 0), "skip should persist a ranking outcome")
    }

    @Test
    fun markSuccessReschedulesTaskForward() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }
        repo.upsert(testTask(id = "recur", title = "Recur", time = 60, dueAt = 1_000))
        val before = awaitItem(repo, "recur").nextDueAt

        vm.markSuccess(repo.getById("recur")!!)
        awaitUntil { (repo.getById("recur")?.nextDueAt ?: 0L) > (before ?: 0L) }

        val after = repo.getById("recur")!!.nextDueAt
        assertNotNull(after)
        assertTrue(after > (before ?: 0L), "completing a task should roll its next occurrence forward")
    }

    @Test
    fun vanishedTaskScoresThenLeavesATombstone() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }
        repo.setProfile(RankingProfile(rank = Rank.GOLD, rankMmr = 1_000, updatedAt = 0))
        repo.upsert(testTask(id = "vanish", title = "One shot", dueAt = 1_000).copy(explicitVanished = true, effectiveVanished = true))
        val item = awaitItem(repo, "vanish")

        vm.markSuccess(item)

        awaitUntil { repo.getById("vanish")?.deleted == true }
        assertTrue(repo.getById("vanish")!!.deleted)
        assertTrue(repo.getAllItems().none { it.id == "vanish" && !it.deleted })
    }

    @Test
    fun repeatedCompletionWhileTheFirstIsPersistingOnlyAppliesOnce() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }
        val originalProfile = RankingProfile(rank = Rank.GOLD, rankMmr = 1_000, updatedAt = 0)
        repo.setProfile(originalProfile)
        repo.upsert(testTask(id = "once", title = "Once", time = 60, dueAt = Clock.System.now().toEpochMilliseconds() + 3_600_000, rarity = TaskRarity.RARE))
        val item = awaitItem(repo, "once")
        val points = RankingSystem.basePointsByTask(repo.getAllItems()).getValue(item.id)
        val expected = RankingSystem.applyOutcome(originalProfile, points, RankingSystem.OutcomeType.SUCCESS, 10_000)

        vm.markSuccess(item)
        vm.markSuccess(item)

        awaitUntil { repo.getById(item.id)?.nextDueAt != item.nextDueAt }
        assertEquals(expected.rank, repo.getProfile().rank)
        assertEquals(expected.rankMmr, repo.getProfile().rankMmr)
    }

    @Test
    fun toggleExpandedFlipsState() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }
        repo.upsert(testTask(id = "folder", title = "Folder", time = 60))
        val before = awaitItem(repo, "folder").isExpanded

        vm.toggleExpanded("folder")
        awaitUntil { repo.getById("folder")?.isExpanded != before }

        assertEquals(!before, repo.getById("folder")!!.isExpanded)
    }

    @Test
    fun refreshOverdueTasksNeverPenalizesAHiddenTaskFolderSibling() = runBlocking {
        val repo = repo()
        val vm = TodoListViewModel(repo, FakeSyncer())
        awaitUntil { repo.getAllItems().isNotEmpty() }
        val originalProfile = RankingProfile(rank = Rank.GOLD, rankMmr = 1_000, updatedAt = 0)
        repo.setProfile(originalProfile)
        repo.upsert(testTask(id = "workout", title = "Workout", time = 60, dueAt = 1_000, rarity = TaskRarity.RARE).copy(kind = NodeKind.TASK_FOLDER, nextDueAt = null))
        // "pushups" is overdue but hidden behind "pullups" (the nearer-due representative).
        repo.upsert(testTask(id = "pushups", title = "Pushups", parentId = "workout", time = 60, dueAt = 100, rarity = TaskRarity.RARE))
        repo.upsert(testTask(id = "pullups", title = "Pullups", parentId = "workout", time = 60, dueAt = 5_000, rarity = TaskRarity.RARE))
        awaitItem(repo, "pushups")
        awaitItem(repo, "pullups")
        val pushupsBefore = repo.getById("pushups")!!.nextDueAt

        vm.refreshOverdueTasks()
        delay(300)

        assertEquals(originalProfile.rankMmr, repo.getProfile().rankMmr, "hidden overdue sibling should not be penalized")
        assertEquals(pushupsBefore, repo.getById("pushups")!!.nextDueAt, "hidden sibling's own deadline should not advance either")
    }

    private suspend fun awaitItem(repo: TodoRepository, id: String): TodoItem {
        awaitUntil { repo.getById(id) != null }
        return repo.getById(id)!!
    }
}
