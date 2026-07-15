package com.todo

import com.todo.model.NodeKind
import com.todo.model.Rank
import com.todo.model.RankingProfile
import com.todo.model.TaskTree
import com.todo.widget.TaskWidgetProjector
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskWidgetProjectorTest {
    @Test
    fun showsFourNearestActionableLeavesAndRankProgress() {
        val tasks = (1..5).map { index ->
            testTask("task-$index", "Task $index", dueAt = index * 60_000L)
        }

        val snapshot = TaskWidgetProjector.project(
            items = TaskTree.ensureRoots(tasks, now = 0),
            profile = RankingProfile(rank = Rank.SILVER, rankMmr = 3_000),
            rankTargetMmr = 12_000,
            now = 0,
        )

        assertEquals(listOf("Task 1", "Task 2", "Task 3", "Task 4"), snapshot.tasks.map { it.title })
        assertEquals(listOf("1m left", "2m left", "3m left", "4m left"), snapshot.tasks.map { it.countdown })
        assertEquals(Rank.SILVER, snapshot.rank)
        assertEquals(25, snapshot.rankProgressPercent)
    }

    @Test
    fun excludesDeletedTasksAndOrganizationalFolders() {
        val snapshot = TaskWidgetProjector.project(
            items = TaskTree.ensureRoots(listOf(
                testTask("folder", "Folder").copy(kind = NodeKind.FOLDER, nextDueAt = null),
                testTask("deleted", "Deleted", dueAt = 1_000).copy(deleted = true),
                testTask("visible", "Visible", dueAt = 2_000),
            ), now = 0),
            profile = RankingProfile(),
            rankTargetMmr = 12_000,
            now = 0,
        )

        assertEquals(listOf("Visible"), snapshot.tasks.map { it.title })
    }
}
