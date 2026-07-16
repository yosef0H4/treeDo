package com.todo.android

import android.os.Bundle
import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
import org.koin.androidx.compose.koinViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !getSystemService(AlarmManager::class.java).canScheduleExactAlarms()) {
            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
        }
        setContent { MaterialTheme { TodoAndroidHost() } }
    }
}

@Composable
private fun TodoAndroidHost(viewModel: TodoListViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler(enabled = uiState.focusedEditorRootId != null) {
        viewModel.backFocusedEditorRoot()
    }

    CompositionLocalProvider(LocalSoundEffects provides koinInject<SoundEffects>()) {
    TodoScreen(
        uiState = uiState,
        config = TodoPlatformUiConfig(
            timeInputMode = TimeInputMode.MANUAL_AM_PM,
            bottomAnchorEditor = true,
            showEditorDividers = true,
            showMainDividers = true,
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
