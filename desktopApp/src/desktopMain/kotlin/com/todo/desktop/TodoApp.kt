package com.todo.desktop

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todo.model.AppHints
import com.todo.model.DAY_ROOT_ID
import com.todo.model.NodeKind
import com.todo.model.RankingSystem
import com.todo.model.RecurringTaskScheduler
import com.todo.model.TaskRarity
import com.todo.model.TodoItem
import com.todo.viewmodel.ScreenMode
import com.todo.viewmodel.TodoListViewModel

private data class EditorDialogState(
    val parentId: String?,
    val item: TodoItem?,
    val title: String,
    val kind: NodeKind,
    val explicitHour: Int?,
    val explicitMinute: Int?,
    val explicitRarity: TaskRarity?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoApp(viewModel: TodoListViewModel, initialMode: ScreenMode? = null) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var dialogState by remember { mutableStateOf<EditorDialogState?>(null) }
    var settingsOpen by remember { mutableStateOf(false) }

    LaunchedEffect(initialMode) {
        initialMode?.let(viewModel::setMode)
    }

    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (uiState.mode == ScreenMode.MAIN) "Tasks" else "Editor") },
                    actions = {
                        IconButton(onClick = viewModel::sync) { Icon(Icons.Default.Refresh, "Sync") }
                        IconButton(onClick = { settingsOpen = true }) { Icon(Icons.Default.Settings, "Settings") }
                        IconButton(onClick = {
                            viewModel.setMode(if (uiState.mode == ScreenMode.MAIN) ScreenMode.EDITOR else ScreenMode.MAIN)
                        }) {
                            Icon(if (uiState.mode == ScreenMode.MAIN) Icons.Default.Edit else Icons.AutoMirrored.Filled.List, "Switch mode")
                        }
                    }
                )
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                if (uiState.mode == ScreenMode.MAIN) {
                    Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(uiState.rankProgress.rank.name.replace('_', ' '))
                            LinearProgressIndicator(progress = { uiState.rankProgress.progress }, modifier = Modifier.fillMaxWidth())
                            Text("${uiState.rankProgress.mmrRemaining} mmr left")
                        }
                    }
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(uiState.mainItems, key = { it.item.id }) { row ->
                            ListItem(
                                headlineContent = { Text(row.item.title) },
                                supportingContent = { Text("${row.countdown} • ${row.basePoints} pts • ${row.rarityLabel}", color = rarityColor(row.rarityToken)) },
                                trailingContent = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(onClick = { viewModel.markSuccess(row.item) }) { Icon(Icons.Default.Check, "Success") }
                                        IconButton(onClick = { viewModel.markFail(row.item) }) { Icon(Icons.Default.SkipNext, "Skip") }
                                    }
                                }
                            )
                        }
                    }
                } else {
                    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomStart) {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp, alignment = Alignment.Bottom),
                        ) {
                            items(uiState.editorItems, key = { it.item.id }) { row ->
                                ListItem(
                                    modifier = Modifier.padding(start = (row.depth * 20).dp),
                                    headlineContent = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            if (row.canExpand) {
                                                IconButton(onClick = { viewModel.toggleExpanded(row.item.id) }) {
                                                    Icon(if (row.item.isExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight, "Expand")
                                                }
                                            }
                                            Text(
                                                row.item.title,
                                                modifier = Modifier.weight(1f).clickable {
                                                    if (row.canExpand) viewModel.toggleExpanded(row.item.id)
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
                                                dialogState = EditorDialogState(
                                                    parentId = row.item.id,
                                                    item = null,
                                                    title = "",
                                                    kind = NodeKind.TASK,
                                                    explicitHour = null,
                                                    explicitMinute = null,
                                                    explicitRarity = null,
                                                )
                                            }) { Icon(Icons.Default.Add, "Add child") }
                                            IconButton(onClick = {
                                                dialogState = EditorDialogState(
                                                    parentId = row.item.parentId,
                                                    item = row.item,
                                                    title = row.item.title,
                                                    kind = row.item.kind,
                                                    explicitHour = row.item.explicitScheduledTimeMinutes?.div(60),
                                                    explicitMinute = row.item.explicitScheduledTimeMinutes?.rem(60),
                                                    explicitRarity = row.item.explicitRarity,
                                                )
                                            }) { Icon(Icons.Default.Edit, "Edit node") }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        dialogState?.let { state ->
            TaskDialog(
                state = state,
                onDismiss = { dialogState = null },
                onDelete = { item ->
                    item?.let { viewModel.deleteItem(it.id) }
                    dialogState = null
                },
                onConfirm = { parentId, item, title, kind, explicitMinutes, explicitRarity ->
                    if (item == null) {
                        viewModel.addItem(parentId ?: DAY_ROOT_ID, kind, title, explicitMinutes, explicitRarity)
                    } else {
                        viewModel.updateItem(item, title, kind, explicitMinutes, explicitRarity)
                    }
                    dialogState = null
                },
            )
        }
        if (settingsOpen) {
            SettingsDialog(
                rankTargetMmr = uiState.settings.rankTargetMmr,
                onDismiss = { settingsOpen = false },
                onSave = {
                    viewModel.updateRankTargetMmr(it)
                    settingsOpen = false
                },
            )
        }
    }
}

@Composable
private fun TaskDialog(
    state: EditorDialogState,
    onDismiss: () -> Unit,
    onDelete: (TodoItem?) -> Unit,
    onConfirm: (String?, TodoItem?, String, NodeKind, Int?, TaskRarity?) -> Unit,
) {
    var title by remember(state) { mutableStateOf(state.title) }
    var kind by remember(state) { mutableStateOf(state.kind) }
    var hasTime by remember(state) { mutableStateOf(state.item?.id == DAY_ROOT_ID || state.explicitHour != null) }
    var hour by remember(state) { mutableIntStateOf(state.explicitHour ?: 7) }
    var minute by remember(state) { mutableIntStateOf(state.explicitMinute ?: 0) }
    var rarity by remember(state) { mutableStateOf(state.explicitRarity) }
    val isRoot = state.item?.id == DAY_ROOT_ID

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (state.item == null) "Add item" else "Edit item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    title,
                    { title = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isRoot,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = kind == NodeKind.TASK, onClick = { if (!isRoot) kind = NodeKind.TASK }, label = { Text("Task") }, enabled = !isRoot)
                    FilterChip(selected = kind == NodeKind.FOLDER, onClick = { if (!isRoot) kind = NodeKind.FOLDER }, label = { Text("Folder") }, enabled = !isRoot)
                }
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
                            if (hasTime) (hour * 60 + minute) else null,
                            rarity,
                    )
                },
                enabled = (title.isNotBlank() || isRoot) && (hasTime || !isRoot),
            ) { Text(if (state.item == null) "Add" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun isPm(hour24: Int): Boolean = hour24 >= 12
private fun displayHour(hour24: Int): Int = when (val hour = hour24 % 12) { 0 -> 12; else -> hour }
private fun to24Hour(hour12: Int, pm: Boolean): Int { val normalized = hour12.coerceIn(1, 12) % 12; return if (pm) normalized + 12 else normalized }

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

private fun rarityColor(token: String): Color = when (token) {
    "COMMON" -> Color.Gray
    "UNCOMMON" -> Color(0xFF4CAF50)
    "RARE" -> Color(0xFF2196F3)
    "EPIC" -> Color(0xFF9C27B0)
    "LEGEND" -> Color(0xFFFF9800)
    "MYTHIC" -> Color(0xFFF44336)
    else -> Color.Unspecified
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
