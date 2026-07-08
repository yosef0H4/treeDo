package com.todo.tui

import com.jakewharton.mosaic.layout.KeyEvent
import com.jakewharton.mosaic.layout.onKeyEvent
import com.jakewharton.mosaic.modifier.Modifier
import com.todo.model.RecurringTaskScheduler
import com.todo.model.TodoItem
import com.todo.viewmodel.ScreenMode
import kotlin.system.exitProcess

private val Enter = KeyEvent("Enter")
private val Escape = KeyEvent("Escape")
private val Backspace = KeyEvent("Backspace")
private val ArrowUp = KeyEvent("ArrowUp")
private val k = KeyEvent("k")
private val ArrowDown = KeyEvent("ArrowDown")
private val j = KeyEvent("j")
private val a = KeyEvent("a")
private val d = KeyEvent("d")
private val s = KeyEvent("s")
private val q = KeyEvent("q")
private val e = KeyEvent("e")
private val f = KeyEvent("f")

internal fun Modifier.onTodoKeyEvent(
    mode: InputMode,
    screenMode: ScreenMode,
    selectedItem: TodoItem?,
    endOfDayMinutes: Int,
    onModeChange: (InputMode) -> Unit,
    onMove: (delta: Int) -> Unit,
    onSuccess: () -> Unit,
    onFail: () -> Unit,
    onDelete: () -> Unit,
    onSync: () -> Unit,
    onSubmitEditor: (TodoItem?, String, String) -> Unit,
    onSubmitEndOfDay: (String) -> Unit,
    onToggleScreen: () -> Unit,
): Modifier = onKeyEvent { event ->
    when (mode) {
        is InputMode.Browsing -> when (event) {
            ArrowUp, k -> onMove(-1)
            ArrowDown, j -> onMove(1)
            Enter -> {
                if (screenMode == ScreenMode.MAIN) {
                    onSuccess()
                } else {
                    if (selectedItem == null) {
                        onModeChange(
                            InputMode.EditingEndOfDay(
                                timeout = RecurringTaskScheduler.formatEditorTime(endOfDayMinutes).lowercase().replace(" ", ""),
                            )
                        )
                        return@onKeyEvent true
                    }
                    val item = selectedItem ?: return@onKeyEvent false
                    onModeChange(
                        InputMode.EditingItem(
                            item = item,
                            title = item.title,
                            timeout = RecurringTaskScheduler.formatEditorTime(item.scheduledTimeMinutes).lowercase().replace(" ", ""),
                        )
                    )
                }
            }
            f -> if (screenMode == ScreenMode.MAIN) onFail() else return@onKeyEvent false
            d -> if (screenMode == ScreenMode.EDITOR) onDelete() else return@onKeyEvent false
            s -> onSync()
            a -> if (screenMode == ScreenMode.EDITOR) onModeChange(InputMode.EditingItem(item = null, title = "", timeout = "7:00am")) else return@onKeyEvent false
            e -> onToggleScreen()
            q, Escape -> exitProcess(0)
            else -> return@onKeyEvent false
        }
        is InputMode.EditingItem -> when (event) {
            ArrowUp, k -> onModeChange(mode.copy(selectedField = EditorField.Title))
            ArrowDown, j -> onModeChange(mode.copy(selectedField = EditorField.Timeout))
            Enter -> {
                if (mode.title.isNotBlank() && parseTimeout(mode.timeout) != null) {
                    onSubmitEditor(mode.item, mode.title.trim(), mode.timeout.trim())
                }
            }
            Escape -> onModeChange(InputMode.Browsing)
            Backspace -> onModeChange(
                when (mode.selectedField) {
                    EditorField.Title -> mode.copy(title = mode.title.dropLast(1))
                    EditorField.Timeout -> mode.copy(timeout = mode.timeout.dropLast(1))
                }
            )
            else -> {
                if (event.key.length != 1 || event.ctrl || event.alt) return@onKeyEvent false
                onModeChange(
                    when (mode.selectedField) {
                        EditorField.Title -> mode.copy(title = mode.title + event.key)
                        EditorField.Timeout -> {
                            val allowed = event.key in "0123456789:apmAPM"
                            if (allowed) mode.copy(timeout = mode.timeout + event.key) else mode
                        }
                    }
                )
            }
        }
        is InputMode.EditingEndOfDay -> when (event) {
            Enter -> if (parseTimeout(mode.timeout) != null) onSubmitEndOfDay(mode.timeout.trim())
            Escape -> onModeChange(InputMode.Browsing)
            Backspace -> onModeChange(mode.copy(timeout = mode.timeout.dropLast(1)))
            else -> {
                if (event.key.length != 1 || event.ctrl || event.alt) return@onKeyEvent false
                val allowed = event.key in "0123456789:apmAPM"
                onModeChange(if (allowed) mode.copy(timeout = mode.timeout + event.key) else mode)
            }
        }
    }
    true
}
