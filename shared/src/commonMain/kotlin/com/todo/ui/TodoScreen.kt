package com.todo.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.todo.model.AppHints
import com.todo.model.DAY_ROOT_ID
import com.todo.model.NodeKind
import com.todo.model.RankingSystem
import com.todo.model.RecurringTaskScheduler
import com.todo.model.TaskRarity
import com.todo.model.TodoItem
import com.todo.viewmodel.ScreenMode
import com.todo.viewmodel.TodoListViewModel
import com.todo.viewmodel.UiState

enum class TimeInputMode {
    MANUAL_AM_PM,
    NATIVE_PICKER,
}

data class TodoPlatformUiConfig(
    val timeInputMode: TimeInputMode,
    val bottomAnchorEditor: Boolean = true,
    val showEditorDividers: Boolean = false,
    val showMainDividers: Boolean = false,
)

private data class EditorDialogState(
    val parentId: String?,
    val item: TodoItem?,
    val title: String,
    val kind: NodeKind,
    val explicitMinutes: Int?,
    val explicitRarity: TaskRarity?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(
    uiState: UiState,
    config: TodoPlatformUiConfig,
    onSync: () -> Unit,
    onToggleMode: () -> Unit,
    onMarkSuccess: (TodoItem) -> Unit,
    onMarkFail: (TodoItem) -> Unit,
    onToggleExpanded: (String) -> Unit,
    onAddItem: (String, NodeKind, String, Int?, TaskRarity?) -> Unit,
    onUpdateItem: (TodoItem, String, NodeKind, Int?, TaskRarity?) -> Unit,
    onDeleteItem: (String) -> Unit,
    onUpdateRankTargetMmr: (Int) -> Unit,
    openTimePicker: ((currentMinutes: Int, onSelected: (Int) -> Unit) -> Unit)? = null,
) {
    var dialogState by remember { mutableStateOf<EditorDialogState?>(null) }
    var settingsOpen by remember { mutableStateOf(false) }

    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (uiState.mode == ScreenMode.MAIN) "Tasks" else "Editor") },
                    actions = {
                        IconButton(onClick = onSync) { Icon(Icons.Default.Refresh, "Sync") }
                        IconButton(onClick = { settingsOpen = true }) { Icon(Icons.Default.Settings, "Settings") }
                        IconButton(onClick = onToggleMode) {
                            Icon(
                                if (uiState.mode == ScreenMode.MAIN) Icons.Default.Edit else Icons.AutoMirrored.Filled.List,
                                "Switch mode",
                            )
                        }
                    },
                )
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                if (uiState.mode == ScreenMode.MAIN) {
                    RankHeader(uiState)
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(uiState.mainItems, key = { it.item.id }) { row ->
                            ListItem(
                                headlineContent = { Text(row.item.title) },
                                supportingContent = { Text("${row.countdown} • ${row.basePoints} pts • ${row.rarityLabel}", color = rarityColor(row.rarityToken)) },
                                trailingContent = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(onClick = { onMarkSuccess(row.item) }) { Icon(Icons.Default.Check, "Success") }
                                        IconButton(onClick = { onMarkFail(row.item) }) { Icon(Icons.Default.SkipNext, "Skip") }
                                    }
                                },
                            )
                            if (config.showMainDividers) HorizontalDivider()
                        }
                    }
                } else {
                    val listContent: @Composable () -> Unit = {
                        LazyColumn(
                            modifier = if (config.bottomAnchorEditor) Modifier.fillMaxWidth() else Modifier.fillMaxSize(),
                            verticalArrangement = if (config.bottomAnchorEditor) {
                                Arrangement.spacedBy(8.dp, alignment = Alignment.Bottom)
                            } else {
                                Arrangement.spacedBy(8.dp)
                            },
                        ) {
                            items(uiState.editorItems, key = { it.item.id }) { row ->
                                ListItem(
                                    modifier = Modifier.padding(start = (row.depth * 20).dp),
                                    headlineContent = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            if (row.canExpand) {
                                                IconButton(onClick = { onToggleExpanded(row.item.id) }) {
                                                    Icon(if (row.item.isExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight, "Expand")
                                                }
                                            }
                                            Text(
                                                row.item.title,
                                                modifier = Modifier.weight(1f).clickable {
                                                    if (row.canExpand) onToggleExpanded(row.item.id)
                                                },
                                            )
                                        }
                                    },
                                    supportingContent = {
                                        Text(
                                            "${RecurringTaskScheduler.formatEditorTime(row.item.effectiveScheduledTimeMinutes)} • ${row.basePoints} pts • ${row.rarityLabel}" +
                                                if (!row.isLeafTask) " • ${if (row.item.kind == NodeKind.FOLDER) "Folder" else "Task"}" else "",
                                            color = rarityColor(row.rarityToken),
                                        )
                                    },
                                    trailingContent = {
                                        Row {
                                            IconButton(onClick = {
                                                dialogState = EditorDialogState(row.item.id, null, "", NodeKind.TASK, null, null)
                                            }) { Icon(Icons.Default.Add, "Add child") }
                                            IconButton(onClick = {
                                                dialogState = EditorDialogState(
                                                    parentId = row.item.parentId,
                                                    item = row.item,
                                                    title = row.item.title,
                                                    kind = row.item.kind,
                                                    explicitMinutes = row.item.explicitScheduledTimeMinutes,
                                                    explicitRarity = row.item.explicitRarity,
                                                )
                                            }) { Icon(Icons.Default.Edit, "Edit item") }
                                        }
                                    },
                                )
                                if (config.showEditorDividers) HorizontalDivider()
                            }
                        }
                    }

                    if (config.bottomAnchorEditor) {
                        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomStart) {
                            listContent()
                        }
                    } else {
                        Box(Modifier.fillMaxSize().padding(16.dp)) { listContent() }
                    }
                }
            }
        }

        dialogState?.let { state ->
            TaskDialog(
                state = state,
                timeInputMode = config.timeInputMode,
                openTimePicker = openTimePicker,
                onDismiss = { dialogState = null },
                onDelete = { item ->
                    item?.let { onDeleteItem(it.id) }
                    dialogState = null
                },
                onConfirm = { parentId, item, title, kind, explicitMinutes, explicitRarity ->
                    if (item == null) onAddItem(parentId ?: DAY_ROOT_ID, kind, title, explicitMinutes, explicitRarity)
                    else onUpdateItem(item, title, kind, explicitMinutes, explicitRarity)
                    dialogState = null
                },
            )
        }
        if (settingsOpen) {
            SettingsDialog(
                rankTargetMmr = uiState.settings.rankTargetMmr,
                onDismiss = { settingsOpen = false },
                onSave = {
                    onUpdateRankTargetMmr(it)
                    settingsOpen = false
                },
            )
        }
    }
}

@Composable
private fun RankHeader(uiState: UiState) {
    Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(uiState.rankProgress.rank.name.replace('_', ' '))
            LinearProgressIndicator(progress = { uiState.rankProgress.progress }, modifier = Modifier.fillMaxWidth())
            Text("${uiState.rankProgress.mmrRemaining} mmr left")
        }
    }
}

@Composable
private fun TaskDialog(
    state: EditorDialogState,
    timeInputMode: TimeInputMode,
    openTimePicker: ((currentMinutes: Int, onSelected: (Int) -> Unit) -> Unit)?,
    onDismiss: () -> Unit,
    onDelete: (TodoItem?) -> Unit,
    onConfirm: (String?, TodoItem?, String, NodeKind, Int?, TaskRarity?) -> Unit,
) {
    var title by remember(state) { mutableStateOf(state.title) }
    var kind by remember(state) { mutableStateOf(state.kind) }
    var hasTime by remember(state) { mutableStateOf(state.item?.id == DAY_ROOT_ID || state.explicitMinutes != null) }
    var hour by remember(state) { mutableIntStateOf(state.explicitMinutes?.div(60) ?: 7) }
    var minute by remember(state) { mutableIntStateOf(state.explicitMinutes?.rem(60) ?: 0) }
    var explicitMinutes by remember(state) { mutableStateOf(state.explicitMinutes) }
    var rarity by remember(state) { mutableStateOf(state.explicitRarity) }
    val isRoot = state.item?.id == DAY_ROOT_ID

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (state.item == null) "Add item" else "Edit item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isRoot,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = kind == NodeKind.TASK, onClick = { if (!isRoot) kind = NodeKind.TASK }, label = { Text("Task") }, enabled = !isRoot)
                    FilterChip(selected = kind == NodeKind.FOLDER, onClick = { if (!isRoot) kind = NodeKind.FOLDER }, label = { Text("Folder") }, enabled = !isRoot)
                }
                when (timeInputMode) {
                    TimeInputMode.NATIVE_PICKER -> {
                        OutlinedButton(
                            onClick = {
                                val initial = explicitMinutes ?: (7 * 60)
                                openTimePicker?.invoke(initial) {
                                    explicitMinutes = it
                                    hasTime = true
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(explicitMinutes?.let(RecurringTaskScheduler::formatEditorTime) ?: "No timeout")
                        }
                        if (!isRoot && explicitMinutes != null) {
                            TextButton(onClick = {
                                explicitMinutes = null
                                hasTime = false
                            }) { Text("Clear timeout") }
                        }
                    }
                    TimeInputMode.MANUAL_AM_PM -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { hasTime = true }) {
                                Text(if (hasTime) RecurringTaskScheduler.formatEditorTime(hour * 60 + minute) else "No timeout")
                            }
                            if (!isRoot && hasTime) {
                                TextButton(onClick = { hasTime = false }) { Text("Clear") }
                            }
                        }
                        if (hasTime) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TimeField("Hour", displayHour(hour), 1, 12, { value -> hour = to24Hour(value, isPm(hour)) }, Modifier.width(120.dp))
                                TimeField("Minute", minute, 0, 59, { minute = it }, Modifier.width(120.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = !isPm(hour), onClick = { hour = to24Hour(displayHour(hour), false) }, label = { Text("AM") })
                                FilterChip(selected = isPm(hour), onClick = { hour = to24Hour(displayHour(hour), true) }, label = { Text("PM") })
                            }
                        }
                    }
                }
                TaskRarity.entries.chunked(3).forEach { rarityRow ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rarityRow.forEach { option ->
                            FilterChip(
                                selected = rarity == option,
                                onClick = { rarity = if (rarity == option && !isRoot) null else option },
                                label = { Text(RankingSystem.rarityLabel(option)) },
                            )
                        }
                    }
                }
                if (!isRoot) {
                    TextButton(onClick = { onDelete(state.item) }, enabled = state.item != null) { Text("Delete") }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        state.parentId,
                        state.item,
                        if (isRoot) state.item.title else title,
                        kind,
                        when (timeInputMode) {
                            TimeInputMode.NATIVE_PICKER -> explicitMinutes
                            TimeInputMode.MANUAL_AM_PM -> if (hasTime) (hour * 60 + minute) else null
                        },
                        rarity,
                    )
                },
                enabled = (title.isNotBlank() || isRoot) && when (timeInputMode) {
                    TimeInputMode.NATIVE_PICKER -> explicitMinutes != null || isRoot
                    TimeInputMode.MANUAL_AM_PM -> hasTime || !isRoot
                },
            ) { Text(if (state.item == null) "Add" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TimeField(label: String, value: Int, min: Int, max: Int, onValueChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value.toString().padStart(2, '0'),
        onValueChange = { raw -> raw.toIntOrNull()?.takeIf { it in min..max }?.let(onValueChange) },
        label = { Text(label) },
        modifier = modifier,
        singleLine = true,
    )
}

@Composable
private fun SettingsDialog(rankTargetMmr: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var value by remember(rankTargetMmr) { mutableStateOf(rankTargetMmr.toString()) }
    var hintsOpen by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Rank target MMR")
                OutlinedTextField(value = value, onValueChange = { value = it.filter(Char::isDigit) }, label = { Text("Target") }, singleLine = true)
                OutlinedButton(onClick = { hintsOpen = true }) { Text("Hints") }
            }
        },
        confirmButton = { TextButton(onClick = { value.toIntOrNull()?.let(onSave) }, enabled = value.toIntOrNull() != null) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (hintsOpen) {
        HintsDialog(onDismiss = { hintsOpen = false })
    }
}

@Composable
private fun HintsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hints") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppHints.all.forEach { Text("\u2022 $it") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

private fun rarityColor(token: String): Color = when (token) {
    "COMMON" -> Color.Gray
    "UNCOMMON" -> Color(0xFF4CAF50)
    "RARE" -> Color(0xFF2196F3)
    "EPIC" -> Color(0xFF9C27B0)
    "LEGEND" -> Color(0xFFFF9800)
    "MYTHIC" -> Color(0xFFF44336)
    else -> Color.Unspecified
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
