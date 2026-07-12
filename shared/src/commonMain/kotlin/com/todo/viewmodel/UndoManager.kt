package com.todo.viewmodel

import com.todo.model.RankingProfile
import com.todo.model.TodoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A full post-recompute snapshot of the persisted state (including soft-deleted rows) taken
 * just before an undoable user action. Undo/redo diff a snapshot against current state and
 * write back only the rows that actually differ, so unrelated changes (sync pulls, timeout
 * failures) that happened in between are never clobbered.
 */
data class UndoSnapshot(
    val label: String,
    val items: List<TodoItem>,
    val profile: RankingProfile,
)

/** Session-scoped undo/redo stacks. Not persisted: undoing across app restarts and an unknown
 * number of intervening syncs is a semantics minefield for no real user value. */
class UndoManager(private val cap: Int = 50) {
    private val undoStack = ArrayDeque<UndoSnapshot>()
    private val redoStack = ArrayDeque<UndoSnapshot>()

    private val _canUndo = MutableStateFlow(false)
    private val _canRedo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo
    val canRedo: StateFlow<Boolean> = _canRedo

    fun record(before: UndoSnapshot) {
        undoStack.addLast(before)
        while (undoStack.size > cap) undoStack.removeFirst()
        redoStack.clear()
        publish()
    }

    /** Pops the undo target, pushing [current] onto the redo stack. */
    fun popUndo(current: UndoSnapshot): UndoSnapshot? {
        val snapshot = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(current)
        publish()
        return snapshot
    }

    /** Pops the redo target, pushing [current] back onto the undo stack. */
    fun popRedo(current: UndoSnapshot): UndoSnapshot? {
        val snapshot = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(current)
        publish()
        return snapshot
    }

    private fun publish() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }
}

/**
 * Equality ignoring sync bookkeeping. Rows that only got `markSynced`/timestamp churn must
 * diff as unchanged, otherwise every undo would rewrite (and re-push) the whole table.
 */
fun TodoItem.contentEquals(other: TodoItem): Boolean =
    copy(updatedAt = 0L, syncedAt = null) == other.copy(updatedAt = 0L, syncedAt = null)

/**
 * Writes [snapshot] back over the current state, touching only rows whose content actually
 * drifted. Restored rows get `updatedAt = now` (so last-write-wins carries the undo to other
 * devices — a stale pre-undo row can never win a later pull) and `syncedAt = null` (so they
 * are pushed). Rows the snapshot agrees with — including unrelated remote changes that landed
 * in between — are never written. Rows created after the snapshot are soft-deleted so the
 * tombstone propagates. If a pull changed the same row after the snapshot, the explicit local
 * undo wins; that is the app's normal LWW conflict model.
 *
 * Returns the restored profile if rank/MMR changed, so the caller can update its state flow.
 */
suspend fun restoreSnapshot(repo: com.todo.repository.TodoStore, snapshot: UndoSnapshot, now: Long): RankingProfile? {
    val currentItems = repo.getAllItems()
    val currentProfile = repo.getProfile()
    val currentById = currentItems.associateBy { it.id }
    val snapshotIds = snapshot.items.mapTo(HashSet()) { it.id }
    val restored = buildList {
        snapshot.items.forEach { old ->
            val current = currentById[old.id]
            if (current == null || !old.contentEquals(current)) add(old.copy(updatedAt = now, syncedAt = null))
        }
        currentItems.forEach { current ->
            if (current.id !in snapshotIds && !current.deleted) add(current.copy(deleted = true, updatedAt = now, syncedAt = null))
        }
    }
    if (restored.isNotEmpty()) {
        val restoredIds = restored.mapTo(HashSet()) { it.id }
        repo.replaceAll(com.todo.model.TaskTree.recompute(currentItems.filterNot { it.id in restoredIds } + restored, now))
    }
    if (snapshot.profile.rank != currentProfile.rank || snapshot.profile.rankMmr != currentProfile.rankMmr) {
        val restoredProfile = snapshot.profile.copy(updatedAt = now)
        repo.setProfile(restoredProfile)
        return restoredProfile
    }
    return null
}
