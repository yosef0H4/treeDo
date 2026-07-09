package com.todo.tui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jakewharton.mosaic.layout.height
import com.jakewharton.mosaic.modifier.Modifier
import com.jakewharton.mosaic.ui.Color
import com.jakewharton.mosaic.ui.Column
import com.jakewharton.mosaic.ui.Row
import com.jakewharton.mosaic.ui.Spacer
import com.jakewharton.mosaic.ui.Text
import com.jakewharton.mosaic.ui.TextStyle
import com.todo.model.RankingSystem
import com.todo.model.RecurringTaskScheduler
import com.todo.model.TaskRarity
import com.todo.model.TodoItem
import com.todo.viewmodel.ScreenMode
import com.todo.viewmodel.TodoListViewModel

private val HeaderColor = Color(0x61, 0xAF, 0xEF)
private val HelpColor = Color(0x5C, 0x63, 0x70)
private val ErrorColor = Color.Red
private val AccentColor = Color(0xE5, 0xB5, 0x67)

internal sealed interface InputMode {
    data object Browsing : InputMode
    data class EditingItem(
        val item: TodoItem?,
        val title: String,
        val timeout: String,
        val rarity: TaskRarity,
        val selectedField: EditorField = EditorField.Title,
        val fieldEditing: Boolean = false,
    ) : InputMode
    data class EditingSettings(
        val rankTargetMmr: String,
        val editing: Boolean = false,
    ) : InputMode
}

internal enum class EditorField { Title, Timeout, Rarity, Save }

@Composable
fun TodoTuiApp(viewModel: TodoListViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedIndex by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf<InputMode>(InputMode.Browsing) }
    val mainItems = uiState.mainItems.take(4)
    val editorItems = uiState.editorItems
    val currentSize = if (uiState.mode == ScreenMode.MAIN) mainItems.size else editorItems.size
    if (selectedIndex > currentSize - 1) selectedIndex = (currentSize - 1).coerceAtLeast(0)

    Column(
        modifier = Modifier.onTodoKeyEvent(
            mode = mode,
            screenMode = uiState.mode,
            selectedMainItem = mainItems.getOrNull(selectedIndex)?.item,
            selectedEditorItem = editorItems.getOrNull(selectedIndex)?.item,
            onModeChange = { mode = it },
            onMove = { delta -> selectedIndex = (selectedIndex + delta).coerceIn(0, (currentSize - 1).coerceAtLeast(0)) },
            onSuccess = { mainItems.getOrNull(selectedIndex)?.item?.let(viewModel::markSuccess) },
            onFail = { mainItems.getOrNull(selectedIndex)?.item?.let(viewModel::markFail) },
            onDelete = { editorItems.getOrNull(selectedIndex)?.item?.let { viewModel.deleteItem(it.id) } },
            onSync = viewModel::sync,
            onSubmitEditor = { item, title, timeout, rarity ->
                val parsed = parseTimeout(timeout) ?: return@onTodoKeyEvent
                if (item == null) viewModel.addItem(title, parsed.first, parsed.second, rarity)
                else viewModel.updateItem(item, title, parsed.first, parsed.second, rarity)
                mode = InputMode.Browsing
            },
            onOpenSettings = { mode = InputMode.EditingSettings(uiState.settings.rankTargetMmr.toString()) },
            onSubmitSettings = { raw ->
                raw.toIntOrNull()?.let(viewModel::updateRankTargetMmr)
                mode = InputMode.Browsing
            },
            onToggleScreen = {
                mode = InputMode.Browsing
                viewModel.setMode(if (uiState.mode == ScreenMode.MAIN) ScreenMode.EDITOR else ScreenMode.MAIN)
            },
        ),
    ) {
        Text("Todo TUI", textStyle = TextStyle.Bold, color = HeaderColor)
        Spacer(Modifier.height(1))
        Text("${uiState.rankProgress.rank.name.replace('_', ' ')}  ${uiState.rankProgress.mmrRemaining} mmr left", color = HeaderColor)
        Text(progressBar(uiState.rankProgress.progress), color = HeaderColor)
        Spacer(Modifier.height(1))

        when (val currentMode = mode) {
            is InputMode.EditingItem -> renderEditorForm(currentMode)
            is InputMode.EditingSettings -> {
                Text("Settings", textStyle = TextStyle.Bold, color = HeaderColor)
                Text(
                    "rank target mmr: ${currentMode.rankTargetMmr}",
                    textStyle = if (currentMode.editing) TextStyle.Invert else TextStyle.Unspecified,
                    color = if (currentMode.editing) AccentColor else Color.Unspecified,
                )
                Text("save", textStyle = if (!currentMode.editing) TextStyle.Invert else TextStyle.Unspecified)
            }
            InputMode.Browsing -> {
                val rowsEmpty = if (uiState.mode == ScreenMode.MAIN) mainItems.isEmpty() else editorItems.isEmpty()
                if (rowsEmpty) {
                    Text(if (uiState.mode == ScreenMode.EDITOR) "No tasks. Press 'a' to add one." else "No tasks.", color = HelpColor)
                } else if (uiState.mode == ScreenMode.MAIN) {
                    mainItems.forEachIndexed { index, row ->
                        Text(
                            "${if (index == selectedIndex) "> " else "  "}${row.item.title}  ${row.countdown}  ${row.basePoints}pts  ${row.rarityLabel}",
                            textStyle = if (index == selectedIndex) TextStyle.Invert else TextStyle.Unspecified,
                            color = rarityColor(row.rarityToken),
                        )
                    }
                } else {
                    editorItems.forEachIndexed { index, row ->
                        Text(
                            "${if (index == selectedIndex) "> " else "  "}${RecurringTaskScheduler.formatEditorTime(row.item.scheduledTimeMinutes)}  ${row.item.title}  ${row.basePoints}pts  ${row.rarityLabel}",
                            textStyle = if (index == selectedIndex) TextStyle.Invert else TextStyle.Unspecified,
                            color = rarityColor(row.rarityToken),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(1))
        when (val current = mode) {
            is InputMode.EditingItem -> {
                val prompt = if (parseTimeout(current.timeout) == null) {
                    "Use h:mmam, h:mmpm, or HH:mm"
                } else if (current.fieldEditing && current.selectedField == EditorField.Rarity) {
                    "→ next rarity  ← previous rarity  Enter done  ↑/↓ leave field"
                } else if (current.fieldEditing) {
                    "Type text  Enter done  ↑/↓ leave field"
                } else {
                    "↑/↓ select  Enter edit  Save row submits  Esc cancels"
                }
                Text(prompt, color = HelpColor, textStyle = TextStyle.Italic)
            }
            is InputMode.EditingSettings -> Text(
                if (current.editing) "Digits only  Enter done  Esc cancels"
                else "Enter edit  ↑/↓ save  Esc cancels",
                color = HelpColor,
                textStyle = TextStyle.Italic,
            )
            InputMode.Browsing -> Text(
                if (uiState.mode == ScreenMode.MAIN) "↑/k ↓/j move  e switch  Enter success  f skip  g settings  s sync  q quit"
                else "↑/k ↓/j move  Enter edit  a add  d delete  e switch  g settings  s sync  q quit",
                color = HelpColor,
                textStyle = TextStyle.Italic,
            )
        }
        uiState.error?.let { Text("Error: $it", textStyle = TextStyle.Bold, color = ErrorColor) }
    }
}

@Composable
private fun renderEditorForm(editing: InputMode.EditingItem) {
    Text(if (editing.item == null) "Add task" else "Edit task", textStyle = TextStyle.Bold, color = HeaderColor)
    Text(
        "title: ${editing.title}",
        textStyle = if (editing.selectedField == EditorField.Title) TextStyle.Invert else TextStyle.Unspecified,
        color = if (editing.selectedField == EditorField.Title && editing.fieldEditing) AccentColor else Color.Unspecified,
    )
    Text(
        "timeout: ${editing.timeout}",
        textStyle = if (editing.selectedField == EditorField.Timeout) TextStyle.Invert else TextStyle.Unspecified,
        color = if (editing.selectedField == EditorField.Timeout && editing.fieldEditing) AccentColor else Color.Unspecified,
    )
    Row {
        Text("rarity: ", textStyle = if (editing.selectedField == EditorField.Rarity) TextStyle.Invert else TextStyle.Unspecified)
        TaskRarity.entries.forEachIndexed { index, rarity ->
            val selected = rarity == editing.rarity
            if (selected) {
                Text(
                    "[",
                    textStyle = if (editing.selectedField == EditorField.Rarity) TextStyle.Invert else TextStyle.Unspecified,
                    color = AccentColor,
                )
            }
            Text(
                RankingSystem.rarityLabel(rarity),
                textStyle = if (editing.selectedField == EditorField.Rarity && selected) TextStyle.Invert else TextStyle.Unspecified,
                color = rarityColor(rarity.name),
            )
            Text(
                if (selected) "]" else "",
                textStyle = if (editing.selectedField == EditorField.Rarity) TextStyle.Invert else TextStyle.Unspecified,
                color = AccentColor,
            )
            if (index != TaskRarity.entries.lastIndex) Text(" ")
        }
    }
    Text("save", textStyle = if (editing.selectedField == EditorField.Save) TextStyle.Invert else TextStyle.Unspecified)
}

internal fun parseTimeout(raw: String): Pair<Int, Int>? {
    val value = raw.trim().lowercase()
    val amPm = Regex("""^(\d{1,2}):(\d{2})\s*([ap]m)$""").matchEntire(value)
    if (amPm != null) {
        val hour12 = amPm.groupValues[1].toIntOrNull() ?: return null
        val minute = amPm.groupValues[2].toIntOrNull() ?: return null
        if (hour12 !in 1..12 || minute !in 0..59) return null
        val meridiem = amPm.groupValues[3].uppercase()
        val normalized = hour12 % 12
        val hour24 = if (meridiem == "PM") normalized + 12 else normalized
        return hour24 to minute
    }
    val twentyFourHour = Regex("""^(\d{1,2}):(\d{2})$""").matchEntire(value)
    if (twentyFourHour != null) {
        val hour = twentyFourHour.groupValues[1].toIntOrNull() ?: return null
        val minute = twentyFourHour.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }
    return null
}

private fun progressBar(progress: Float): String {
    val filled = (progress * 10).toInt().coerceIn(0, 10)
    return "[" + "#".repeat(filled) + ".".repeat(10 - filled) + "]"
}

private fun rarityColor(token: String): Color = when (token) {
    "COMMON" -> Color(0x80, 0x80, 0x80)
    "UNCOMMON" -> Color(0x4C, 0xAF, 0x50)
    "RARE" -> Color(0x21, 0x96, 0xF3)
    "EPIC" -> Color(0x9C, 0x27, 0xB0)
    "LEGEND" -> Color(0xFF, 0x98, 0x00)
    "MYTHIC" -> Color(0xF4, 0x43, 0x36)
    else -> Color.Unspecified
}
