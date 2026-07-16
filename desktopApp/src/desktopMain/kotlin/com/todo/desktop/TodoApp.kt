package com.todo.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todo.sound.LocalSoundEffects
import com.todo.sound.SoundEffects
import com.todo.ui.TimeInputMode
import org.koin.compose.koinInject
import com.todo.ui.TodoPlatformUiConfig
import com.todo.ui.TodoScreen
import com.todo.viewmodel.ScreenMode
import com.todo.viewmodel.TodoListViewModel

@Composable
fun TodoApp(viewModel: TodoListViewModel, initialMode: ScreenMode? = null) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialMode) {
        initialMode?.let(viewModel::setMode)
    }

    CompositionLocalProvider(LocalSoundEffects provides koinInject<SoundEffects>()) {
    TodoScreen(
        uiState = uiState,
        config = TodoPlatformUiConfig(
            timeInputMode = TimeInputMode.MANUAL_AM_PM,
            bottomAnchorEditor = true,
            showEditorDividers = false,
            showMainDividers = false,
        ),
        onSync = viewModel::sync,
        onToggleMode = {
            viewModel.setMode(if (uiState.mode == ScreenMode.MAIN) ScreenMode.EDITOR else ScreenMode.MAIN)
        },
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
        onUpdateSoundEnabled = viewModel::updateSoundEnabled,
        onUpdateSoundVolume = viewModel::updateSoundVolume,
        onRememberQuickAddParent = viewModel::rememberQuickAddParent,
        onUndo = viewModel::undo,
        onRedo = viewModel::redo,
        onSetFocusedEditorRoot = viewModel::setFocusedEditorRoot,
        onNavigateEditorPath = viewModel::navigateEditorPath,
    )
    }
}
