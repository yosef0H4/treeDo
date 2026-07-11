package com.todo.android

import android.app.TimePickerDialog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todo.ui.TimeInputMode
import com.todo.ui.TodoPlatformUiConfig
import com.todo.ui.TodoScreen
import com.todo.viewmodel.ScreenMode
import com.todo.viewmodel.TodoListViewModel
import org.koin.androidx.compose.koinViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { TodoAndroidHost() } }
    }
}

@Composable
private fun TodoAndroidHost(viewModel: TodoListViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    BackHandler(enabled = uiState.focusedEditorRootId != null) {
        viewModel.backFocusedEditorRoot()
    }

    TodoScreen(
        uiState = uiState,
        config = TodoPlatformUiConfig(
            timeInputMode = TimeInputMode.NATIVE_PICKER,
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
        onAddItem = viewModel::addItem,
        onUpdateItem = viewModel::updateItem,
        onDeleteItem = viewModel::deleteItem,
        onMoveItem = viewModel::moveItem,
        onSetRotationChild = viewModel::setRotationChild,
        onUpdateRankTargetMmr = viewModel::updateRankTargetMmr,
        onSetFocusedEditorRoot = viewModel::setFocusedEditorRoot,
        openTimePicker = { currentMinutes, onSelected ->
            val initialHour = currentMinutes / 60
            val initialMinute = currentMinutes % 60
            TimePickerDialog(
                context,
                { _, hour, minute -> onSelected(hour * 60 + minute) },
                initialHour,
                initialMinute,
                false,
            ).show()
        },
    )
}
