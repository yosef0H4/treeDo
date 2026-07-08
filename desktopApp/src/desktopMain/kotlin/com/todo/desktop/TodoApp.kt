package com.todo.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todo.model.RecurringTaskScheduler
import com.todo.model.TodoItem
import com.todo.viewmodel.ScreenMode
import com.todo.viewmodel.TodoListViewModel

private data class EditorDialogState(
    val item: TodoItem?,
    val title: String,
    val hour: Int,
    val minute: Int,
)

private data class EndOfDayDialogState(
    val hour: Int,
    val minute: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoApp(viewModel: TodoListViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var dialogState by remember { mutableStateOf<EditorDialogState?>(null) }
    var endOfDayDialogState by remember { mutableStateOf<EndOfDayDialogState?>(null) }

    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (uiState.mode == ScreenMode.MAIN) "Tasks" else "Editor") },
                    actions = {
                        IconButton(onClick = viewModel::sync) { Icon(Icons.Default.Refresh, "Sync") }
                        IconButton(onClick = {
                            viewModel.setMode(if (uiState.mode == ScreenMode.MAIN) ScreenMode.EDITOR else ScreenMode.MAIN)
                        }) {
                            Icon(if (uiState.mode == ScreenMode.MAIN) Icons.Default.Edit else Icons.AutoMirrored.Filled.List, "Switch mode")
                        }
                    }
                )
            },
            floatingActionButton = {
                if (uiState.mode == ScreenMode.EDITOR) {
                    FloatingActionButton(
                        onClick = { dialogState = EditorDialogState(null, "", 7, 0) }
                    ) {
                        Icon(Icons.Default.Add, "Add task")
                    }
                }
            },
        ) { padding ->
            if (uiState.mode == ScreenMode.MAIN) {
                LazyColumn(Modifier.padding(padding).fillMaxSize()) {
                    items(uiState.mainItems.take(4), key = { it.item.id }) { uiItem ->
                        ListItem(
                            headlineContent = { Text(uiItem.item.title) },
                            supportingContent = { Text(uiItem.countdown) },
                            trailingContent = {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(onClick = { viewModel.markSuccess(uiItem.item) }) { Icon(Icons.Default.Check, "Success") }
                                    IconButton(onClick = { viewModel.markFail(uiItem.item) }) { Icon(Icons.Default.Close, "Fail") }
                                }
                            }
                        )
                    }
                }
            } else {
                EditorScreen(
                    items = uiState.editorItems,
                    endOfDayMinutes = uiState.endOfDayMinutes,
                    onEditEndOfDay = {
                        endOfDayDialogState = EndOfDayDialogState(
                            hour = uiState.endOfDayMinutes / 60,
                            minute = uiState.endOfDayMinutes % 60,
                        )
                    },
                    onEdit = { item ->
                        dialogState = EditorDialogState(
                            item,
                            item.title,
                            item.scheduledTimeMinutes / 60,
                            item.scheduledTimeMinutes % 60,
                        )
                    },
                    onDelete = viewModel::deleteItem,
                    modifier = Modifier.padding(padding),
                )
            }
        }

        dialogState?.let { state ->
            TaskDialog(
                state = state,
                onDismiss = { dialogState = null },
                onConfirm = { item, title, hour, minute ->
                    if (item == null) viewModel.addItem(title, hour, minute)
                    else viewModel.updateItem(item, title, hour, minute)
                    dialogState = null
                },
            )
        }

        endOfDayDialogState?.let { state ->
            EndOfDayDialog(
                state = state,
                onDismiss = { endOfDayDialogState = null },
                onConfirm = { hour, minute ->
                    viewModel.updateEndOfDay(hour, minute)
                    endOfDayDialogState = null
                },
            )
        }
    }
}

@Composable
private fun EditorScreen(
    items: List<TodoItem>,
    endOfDayMinutes: Int,
    onEditEndOfDay: () -> Unit,
    onEdit: (TodoItem) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item("end-of-day") {
            ListItem(
                headlineContent = { Text("End of day") },
                supportingContent = { Text(RecurringTaskScheduler.formatEditorTime(endOfDayMinutes)) },
                trailingContent = {
                    IconButton(onClick = onEditEndOfDay) { Icon(Icons.Default.Edit, "Edit end of day") }
                }
            )
        }
        items(items, key = { it.id }) { item ->
            ListItem(
                headlineContent = { Text(item.title) },
                supportingContent = { Text(RecurringTaskScheduler.formatEditorTime(item.scheduledTimeMinutes)) },
                trailingContent = {
                    Row {
                        IconButton(onClick = { onEdit(item) }) { Icon(Icons.Default.Edit, "Edit task") }
                        IconButton(onClick = { onDelete(item.id) }) { Icon(Icons.Default.Delete, "Delete task") }
                    }
                }
            )
        }
    }
}

@Composable
private fun TaskDialog(
    state: EditorDialogState,
    onDismiss: () -> Unit,
    onConfirm: (TodoItem?, String, Int, Int) -> Unit,
) {
    var title by remember(state) { mutableStateOf(state.title) }
    var hour by remember(state) { mutableIntStateOf(state.hour) }
    var minute by remember(state) { mutableIntStateOf(state.minute) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (state.item == null) "Add task" else "Edit task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeField("Hour", displayHour(hour), 1, 12, { value -> hour = to24Hour(value, isPm(hour)) }, Modifier.width(120.dp))
                    TimeField("Minute", minute, 0, 59, { minute = it }, Modifier.width(120.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isPm(hour),
                        onClick = { hour = to24Hour(displayHour(hour), false) },
                        label = { Text("AM") },
                    )
                    FilterChip(
                        selected = isPm(hour),
                        onClick = { hour = to24Hour(displayHour(hour), true) },
                        label = { Text("PM") },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(state.item, title, hour, minute) },
                enabled = title.isNotBlank(),
            ) {
                Text(if (state.item == null) "Add" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun EndOfDayDialog(
    state: EndOfDayDialogState,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    var hour by remember(state) { mutableIntStateOf(state.hour) }
    var minute by remember(state) { mutableIntStateOf(state.minute) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("End of day") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeField("Hour", displayHour(hour), 1, 12, { value -> hour = to24Hour(value, isPm(hour)) }, Modifier.width(120.dp))
                    TimeField("Minute", minute, 0, 59, { minute = it }, Modifier.width(120.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isPm(hour),
                        onClick = { hour = to24Hour(displayHour(hour), false) },
                        label = { Text("AM") },
                    )
                    FilterChip(
                        selected = isPm(hour),
                        onClick = { hour = to24Hour(displayHour(hour), true) },
                        label = { Text("PM") },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(hour, minute) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun isPm(hour24: Int): Boolean = hour24 >= 12

private fun displayHour(hour24: Int): Int = when (val hour = hour24 % 12) {
    0 -> 12
    else -> hour
}

private fun to24Hour(hour12: Int, pm: Boolean): Int {
    val normalized = hour12.coerceIn(1, 12) % 12
    return if (pm) normalized + 12 else normalized
}

@Composable
private fun TimeField(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value.toString().padStart(2, '0'),
        onValueChange = { raw -> raw.toIntOrNull()?.takeIf { it in min..max }?.let(onValueChange) },
        label = { Text(label) },
        modifier = modifier,
        singleLine = true,
    )
}
