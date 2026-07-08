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
import com.jakewharton.mosaic.ui.Spacer
import com.jakewharton.mosaic.ui.Text
import com.jakewharton.mosaic.ui.TextStyle
import com.todo.model.RecurringTaskScheduler
import com.todo.model.TodoItem
import com.todo.viewmodel.ScreenMode
import com.todo.viewmodel.TodoListViewModel

private val HeaderColor = Color(0x61, 0xAF, 0xEF)
private val HelpColor = Color(0x5C, 0x63, 0x70)
private val ErrorColor = Color.Red

internal sealed interface InputMode {
    data object Browsing : InputMode
    data class EditingItem(
        val item: TodoItem?,
        val title: String,
        val timeout: String,
        val selectedField: EditorField = EditorField.Title,
    ) : InputMode
    data class EditingEndOfDay(
        val timeout: String,
    ) : InputMode
}

internal enum class EditorField { Title, Timeout }

@Composable
fun TodoTuiApp(viewModel: TodoListViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedIndex by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf<InputMode>(InputMode.Browsing) }
    val items = if (uiState.mode == ScreenMode.MAIN) uiState.mainItems.take(4).map { it.item } else uiState.editorItems
    val editorSelectionMax = if (uiState.mode == ScreenMode.EDITOR) items.size else items.lastIndex
    if (selectedIndex > editorSelectionMax) selectedIndex = editorSelectionMax.coerceAtLeast(0)

    Column(
        modifier = Modifier.onTodoKeyEvent(
            mode = mode,
            screenMode = uiState.mode,
            selectedItem = if (uiState.mode == ScreenMode.EDITOR) items.getOrNull(selectedIndex - 1) else items.getOrNull(selectedIndex),
            endOfDayMinutes = uiState.endOfDayMinutes,
            onModeChange = { mode = it },
            onMove = {
                val maxIndex = if (uiState.mode == ScreenMode.EDITOR) items.size else items.lastIndex.coerceAtLeast(0)
                selectedIndex = (selectedIndex + it).coerceIn(0, maxIndex)
            },
            onSuccess = { items.getOrNull(selectedIndex)?.let(viewModel::markSuccess) },
            onFail = { items.getOrNull(selectedIndex)?.let(viewModel::markFail) },
            onDelete = { if (uiState.mode == ScreenMode.EDITOR) items.getOrNull(selectedIndex - 1)?.let { viewModel.deleteItem(it.id) } },
            onSync = viewModel::sync,
            onSubmitEditor = { item, title, timeout ->
                val parsed = parseTimeout(timeout) ?: return@onTodoKeyEvent
                if (item == null) viewModel.addItem(title, parsed.first, parsed.second)
                else viewModel.updateItem(item, title, parsed.first, parsed.second)
                mode = InputMode.Browsing
            },
            onSubmitEndOfDay = { timeout ->
                val parsed = parseTimeout(timeout) ?: return@onTodoKeyEvent
                viewModel.updateEndOfDay(parsed.first, parsed.second)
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

        when (val currentMode = mode) {
            is InputMode.EditingItem -> renderEditorForm(currentMode)
            is InputMode.EditingEndOfDay -> renderEndOfDayForm(currentMode)
            InputMode.Browsing -> if (items.isEmpty()) {
                Text(if (uiState.mode == ScreenMode.EDITOR) "No tasks. Press 'a' to add one." else "No tasks.", color = HelpColor)
            } else {
                if (uiState.mode == ScreenMode.EDITOR) {
                    Text(
                        "${if (selectedIndex == 0) "> " else "  "}end of day: ${RecurringTaskScheduler.formatEditorTime(uiState.endOfDayMinutes)}",
                        textStyle = if (selectedIndex == 0) TextStyle.Invert else TextStyle.Unspecified,
                    )
                }
                items.forEachIndexed { index, item ->
                    if (uiState.mode == ScreenMode.MAIN) {
                        val countdown = uiState.mainItems.take(4).firstOrNull { it.item.id == item.id }?.countdown.orEmpty()
                        Text(
                            "${if (index == selectedIndex) "> " else "  "}${item.title}  $countdown",
                            textStyle = if (index == selectedIndex) TextStyle.Invert else TextStyle.Unspecified,
                        )
                    } else {
                        val displayIndex = index + 1
                        Text(
                            "${if (displayIndex == selectedIndex) "> " else "  "}${RecurringTaskScheduler.formatEditorTime(item.scheduledTimeMinutes)}  ${item.title}",
                            textStyle = if (displayIndex == selectedIndex) TextStyle.Invert else TextStyle.Unspecified,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(1))
        when (val current = mode) {
            is InputMode.EditingItem -> {
                val prompt = if (parseTimeout(current.timeout) == null) "Use h:mmam, h:mmpm, or HH:mm" else "Enter saves  Esc cancels"
                Text(prompt, color = HelpColor, textStyle = TextStyle.Italic)
            }
            is InputMode.EditingEndOfDay -> {
                val prompt = if (parseTimeout(current.timeout) == null) "Use h:mmam, h:mmpm, or HH:mm" else "Enter saves  Esc cancels"
                Text(prompt, color = HelpColor, textStyle = TextStyle.Italic)
            }
            InputMode.Browsing -> Text(
                if (uiState.mode == ScreenMode.MAIN) {
                    "↑/k ↓/j move  e switch  Enter success  f fail  s sync  q quit"
                } else {
                    "↑/k ↓/j move  Enter edit  a add  d delete  e switch  s sync  q quit"
                },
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
    )
    Text(
        "timeout: ${editing.timeout}",
        textStyle = if (editing.selectedField == EditorField.Timeout) TextStyle.Invert else TextStyle.Unspecified,
    )
}

@Composable
private fun renderEndOfDayForm(editing: InputMode.EditingEndOfDay) {
    Text("Edit end of day", textStyle = TextStyle.Bold, color = HeaderColor)
    Text(
        "end of day: ${editing.timeout}",
        textStyle = TextStyle.Invert,
    )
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
