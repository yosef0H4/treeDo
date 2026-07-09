package com.todo.android

import android.app.TimePickerDialog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import org.koin.androidx.compose.koinViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { TodoScreen() } }
    }
}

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
fun TodoScreen(viewModel: TodoListViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var dialogState by remember { mutableStateOf<EditorDialogState?>(null) }
    var settingsOpen by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (uiState.mode == ScreenMode.MAIN) "Tasks" else "Editor") },
                actions = {
                    IconButton(onClick = { viewModel.sync() }) { Icon(Icons.Default.Refresh, "Sync") }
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
                RankHeader(
                    rank = uiState.rankProgress.rank.name.replace('_', ' '),
                    progress = uiState.rankProgress.progress,
                    mmrRemaining = uiState.rankProgress.mmrRemaining,
                )
                LazyColumn(Modifier.fillMaxSize()) {
                    items(uiState.mainItems, key = { it.item.id }) { uiItem ->
                        ListItem(
                            headlineContent = { Text(uiItem.item.title) },
                            supportingContent = {
                                Column {
                                    Text(uiItem.countdown)
                                    Text("${uiItem.basePoints} pts • ${uiItem.rarityLabel}", color = rarityColor(uiItem.rarityToken))
                                }
                            },
                            trailingContent = {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(onClick = { viewModel.markSuccess(uiItem.item) }) { Icon(Icons.Default.Check, "Success") }
                                    IconButton(onClick = { viewModel.markFail(uiItem.item) }) { Icon(Icons.Default.SkipNext, "Skip") }
                                }
                            }
                        )
                        HorizontalDivider()
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    "${RecurringTaskScheduler.formatEditorTime(row.item.effectiveScheduledTimeMinutes)} • ${row.basePoints} pts • ${row.rarityLabel}",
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
                                            row.item.parentId,
                                            row.item,
                                            row.item.title,
                                            row.item.kind,
                                            row.item.explicitScheduledTimeMinutes,
                                            row.item.explicitRarity,
                                        )
                                    }) { Icon(Icons.Default.Edit, "Edit item") }
                                }
                            }
                        )
                        HorizontalDivider()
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
                if (item == null) viewModel.addItem(parentId ?: DAY_ROOT_ID, kind, title, explicitMinutes, explicitRarity)
                else viewModel.updateItem(item, title, kind, explicitMinutes, explicitRarity)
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

@Composable
private fun RankHeader(rank: String, progress: Float, mmrRemaining: Int) {
    Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().padding(12.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(rank, style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Text("$mmrRemaining mmr left")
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
    val context = LocalContext.current
    var title by remember(state) { mutableStateOf(state.title) }
    var kind by remember(state) { mutableStateOf(state.kind) }
    var explicitMinutes by remember(state) { mutableStateOf(state.explicitMinutes) }
    var rarity by remember(state) { mutableStateOf(state.explicitRarity) }
    val isRoot = state.item?.id == DAY_ROOT_ID

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (state.item == null) "Add item" else "Edit item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !isRoot)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = kind == NodeKind.TASK, onClick = { if (!isRoot) kind = NodeKind.TASK }, label = { Text("Task") }, enabled = !isRoot)
                    FilterChip(selected = kind == NodeKind.FOLDER, onClick = { if (!isRoot) kind = NodeKind.FOLDER }, label = { Text("Folder") }, enabled = !isRoot)
                }
                OutlinedButton(
                    onClick = {
                        val initial = explicitMinutes ?: (7 * 60)
                        TimePickerDialog(context, { _, h, m -> explicitMinutes = h * 60 + m }, initial / 60, initial % 60, false).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(explicitMinutes?.let(RecurringTaskScheduler::formatEditorTime) ?: "No timeout")
                }
                if (!isRoot && explicitMinutes != null) {
                    TextButton(onClick = { explicitMinutes = null }) { Text("Clear timeout") }
                }
                RarityPicker(selected = rarity, isRoot = isRoot, onSelect = {
                    rarity = if (rarity == it && !isRoot) null else it
                })
                if (!isRoot) {
                    TextButton(onClick = { onDelete(state.item) }, enabled = state.item != null) { Text("Delete") }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(state.parentId, state.item, if (isRoot) state.item.title else title, kind, explicitMinutes, rarity) },
                enabled = (title.isNotBlank() || isRoot) && (explicitMinutes != null || isRoot),
            ) {
                Text(if (state.item == null) "Add" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RarityPicker(selected: TaskRarity?, isRoot: Boolean, onSelect: (TaskRarity) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Rarity")
        TaskRarity.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach {
                    FilterChip(selected = selected == it, onClick = { onSelect(it) }, label = { Text(RankingSystem.rarityLabel(it)) }, enabled = true)
                }
            }
        }
        if (!isRoot && selected != null) {
            TextButton(onClick = { onSelect(selected) }) { Text("Clear rarity") }
        }
    }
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
                OutlinedTextField(value = value, onValueChange = { value = it.filter(Char::isDigit) }, singleLine = true, label = { Text("Target") })
                OutlinedButton(onClick = { hintsOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("Hints") }
            }
        },
        confirmButton = {
            TextButton(onClick = { value.toIntOrNull()?.let(onSave) }, enabled = value.toIntOrNull() != null) { Text("Save") }
        },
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
