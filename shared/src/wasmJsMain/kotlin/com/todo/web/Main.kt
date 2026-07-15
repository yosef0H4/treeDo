package com.todo.web

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.todo.model.AppSettings
import com.todo.model.RankingProfile
import com.todo.model.TaskTree
import com.todo.model.TodoItem
import com.todo.repository.TodoStore
import com.todo.sync.Syncer
import com.todo.ui.TimeInputMode
import com.todo.ui.TodoPlatformUiConfig
import com.todo.ui.TodoScreen
import com.todo.viewmodel.ScreenMode
import com.todo.viewmodel.TodoListViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Browser-first storage for the Wasm build. It keeps the complete app interactive without
 * pulling in the native SQLite drivers used by Android and desktop. Refreshing starts a clean
 * tree; sync is intentionally a no-op until browser account sync is introduced.
 */
private class BrowserTodoStore : TodoStore {
    private val items = MutableStateFlow(TaskTree.ensureRoots(emptyList()))
    private var profile = RankingProfile()
    private var settings = AppSettings()
    private var syncCursor: Long? = null
    private var lastQuickAddParentId: String? = null

    override fun observeItems(): Flow<List<TodoItem>> = items.asStateFlow()
    override suspend fun getById(id: String): TodoItem? = items.value.firstOrNull { it.id == id }
    override suspend fun replaceAll(items: List<TodoItem>) { this.items.value = TaskTree.recompute(TaskTree.ensureRoots(items)) }
    override suspend fun upsert(item: TodoItem) {
        val current = items.value
        this.items.value = TaskTree.recompute(TaskTree.ensureRoots(current.filterNot { it.id == item.id } + item))
    }
    override suspend fun softDeleteSubtree(id: String, now: Long) {
        val subtree = TaskTree.subtreeIds(items.value, id)
        items.value = TaskTree.recompute(items.value.map { if (it.id in subtree) it.copy(deleted = true, updatedAt = now) else it })
    }
    override suspend fun getAllItems(): List<TodoItem> = items.value
    override suspend fun pendingSync(): List<TodoItem> = emptyList()
    override suspend fun markSynced(id: String, at: Long) = Unit
    override suspend fun getSyncCursor(): Long? = syncCursor
    override suspend fun setSyncCursor(ts: Long) { syncCursor = ts }
    override suspend fun getProfile(): RankingProfile = profile
    override suspend fun setProfile(profile: RankingProfile) { this.profile = profile }
    override suspend fun getSettings(): AppSettings = settings
    override suspend fun setSettings(settings: AppSettings) { this.settings = settings }
    override suspend fun getLastQuickAddParentId(): String? = lastQuickAddParentId
    override suspend fun setLastQuickAddParentId(id: String) { lastQuickAddParentId = id }
    override suspend fun ensureDayRoot() { items.value = TaskTree.ensureRoots(items.value) }
}

private object BrowserSyncer : Syncer {
    override suspend fun sync() = Unit
}

@Composable
private fun BrowserApp(viewModel: TodoListViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    TodoScreen(
        uiState = uiState,
        config = TodoPlatformUiConfig(timeInputMode = TimeInputMode.MANUAL_AM_PM),
        onSync = viewModel::sync,
        onToggleMode = { viewModel.setMode(if (uiState.mode == ScreenMode.MAIN) ScreenMode.EDITOR else ScreenMode.MAIN) },
        onMarkSuccess = viewModel::markSuccess,
        onMarkSkip = viewModel::markSkip,
        onToggleExpanded = viewModel::toggleExpanded,
        onAddItem = { parent, kind, title, icon, time, rarity, vanished, day, reminders -> viewModel.addItem(parent, kind, title, icon, time, rarity, vanished, day, reminders) },
        onUpdateItem = { item, parent, title, kind, icon, time, rarity, vanished, deleteChildren, day, reminders -> viewModel.updateItem(item, parent, title, kind, icon, time, rarity, vanished, deleteChildren, day, reminders) },
        onDeleteItem = viewModel::deleteItem,
        onMoveItem = viewModel::moveItem,
        onSetRotationChild = viewModel::setRotationChild,
        onUpdateRankTargetMmr = viewModel::updateRankTargetMmr,
        onUpdatePerformanceMode = viewModel::updatePerformanceMode,
        onUpdateDeadlineResultNotifications = viewModel::updateDeadlineResultNotifications,
        onRememberQuickAddParent = viewModel::rememberQuickAddParent,
        onUndo = viewModel::undo,
        onRedo = viewModel::redo,
        onSetFocusedEditorRoot = viewModel::setFocusedEditorRoot,
        onNavigateEditorPath = viewModel::navigateEditorPath,
    )
}

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val viewModel = TodoListViewModel(BrowserTodoStore(), BrowserSyncer, BrowserReminderScheduler())
    ComposeViewport(viewportContainerId = "root") { BrowserApp(viewModel) }
}
