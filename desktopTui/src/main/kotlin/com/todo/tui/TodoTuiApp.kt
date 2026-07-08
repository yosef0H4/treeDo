package com.todo.tui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.todo.model.TodoItem
import com.todo.viewmodel.TodoListViewModel

private val HeaderColor = Color(0x61, 0xAF, 0xEF)
private val HelpColor = Color(0x5C, 0x63, 0x70)
private val DoneColor = Color(0x98, 0xC3, 0x79)
private val ErrorColor = Color.Red

internal sealed interface InputMode {
    data object Browsing : InputMode
    data class AddingItem(val buffer: String = "") : InputMode
}

@Composable
fun TodoTuiApp(viewModel: TodoListViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedIndex by remember { mutableStateOf(0) }
    var mode by remember { mutableStateOf<InputMode>(InputMode.Browsing) }

    val items = uiState.items
    if (selectedIndex > items.lastIndex) selectedIndex = items.lastIndex.coerceAtLeast(0)

    Column(
        modifier = Modifier.onTodoKeyEvent(
            mode = mode,
            onModeChange = { mode = it },
            onMove = { delta -> selectedIndex = (selectedIndex + delta).coerceIn(0, items.lastIndex.coerceAtLeast(0)) },
            onToggle = { items.getOrNull(selectedIndex)?.let(viewModel::toggleDone) },
            onDelete = { items.getOrNull(selectedIndex)?.let { viewModel.deleteItem(it.id) } },
            onSync = viewModel::sync,
            onAdd = { title -> viewModel.addItem(title) },
        ),
    ) {
        Text("Todo — desktop TUI", textStyle = TextStyle.Bold, color = HeaderColor)
        Spacer(Modifier.height(1))

        if (items.isEmpty()) {
            Text("No items yet — press 'a' to add one.", color = HelpColor)
        } else {
            items.forEachIndexed { index, item ->
                TodoRow(item, selected = index == selectedIndex)
            }
        }

        Spacer(Modifier.height(1))

        when (val m = mode) {
            is InputMode.AddingItem -> Text(
                "New item> ${m.buffer}",
                textStyle = TextStyle.Italic,
                color = HeaderColor,
            )
            InputMode.Browsing -> Text(
                "↑/k ↓/j move  Enter/Space toggle  a add  d delete  s sync  q quit",
                textStyle = TextStyle.Italic,
                color = HelpColor,
            )
        }

        uiState.error?.let { Text("Error: $it", textStyle = TextStyle.Bold, color = ErrorColor) }
    }
}

@Composable
private fun TodoRow(item: TodoItem, selected: Boolean) {
    val checkbox = if (item.done) "[x]" else "[ ]"
    val prefix = if (selected) "> " else "  "
    Text(
        "$prefix$checkbox ${item.title}",
        textStyle = if (selected) TextStyle.Invert else TextStyle.Unspecified,
        color = if (item.done) DoneColor else Color.Unspecified,
    )
}
