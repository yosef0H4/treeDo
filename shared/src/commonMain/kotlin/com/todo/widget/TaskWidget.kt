package com.todo.widget

import com.todo.model.Rank
import com.todo.model.RankingProfile
import com.todo.model.RankingSystem
import com.todo.model.RecurringTaskScheduler
import com.todo.model.TaskTree
import com.todo.model.TodoItem

data class WidgetTask(val title: String, val countdown: String)

data class WidgetSnapshot(
    val rank: Rank,
    val rankProgressPercent: Int,
    val tasks: List<WidgetTask>,
)

object TaskWidgetProjector {
    fun project(
        items: List<TodoItem>,
        profile: RankingProfile,
        rankTargetMmr: Int,
        now: Long,
    ): WidgetSnapshot {
        val tree = TaskTree.resolve(items)
        val tasks = tree.representativeLeaves(rootId = null, now = now).take(4).map { item ->
            WidgetTask(
                title = item.title,
                countdown = RecurringTaskScheduler.formatCountdown(item.nextDueAt ?: now, now),
            )
        }
        val progress = RankingSystem.progress(profile, rankTargetMmr)
        return WidgetSnapshot(
            rank = progress.rank,
            rankProgressPercent = (progress.progress.coerceIn(0f, 1f) * 100).toInt(),
            tasks = tasks,
        )
    }
}

interface TaskWidgetUpdater {
    suspend fun refresh()
}

object NoOpTaskWidgetUpdater : TaskWidgetUpdater {
    override suspend fun refresh() = Unit
}
