package com.todo.tui

import com.jakewharton.mosaic.layout.KeyEvent
import com.jakewharton.mosaic.layout.onKeyEvent
import com.jakewharton.mosaic.modifier.Modifier
import com.todo.model.RankingSystem
import com.todo.model.RecurringTaskScheduler
import com.todo.model.TaskRarity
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
private val ArrowLeft = KeyEvent("ArrowLeft")
private val ArrowRight = KeyEvent("ArrowRight")
private val a = KeyEvent("a")
private val d = KeyEvent("d")
private val s = KeyEvent("s")
private val q = KeyEvent("q")
private val e = KeyEvent("e")
private val f = KeyEvent("f")
private val g = KeyEvent("g")

internal fun Modifier.onTodoKeyEvent(
    mode: InputMode,
    screenMode: ScreenMode,
    selectedMainItem: TodoItem?,
    selectedEditorItem: TodoItem?,
    onModeChange: (InputMode) -> Unit,
    onMove: (delta: Int) -> Unit,
    onSuccess: () -> Unit,
    onFail: () -> Unit,
    onDelete: () -> Unit,
    onSync: () -> Unit,
    onSubmitEditor: (TodoItem?, String, String, TaskRarity) -> Unit,
    onOpenSettings: () -> Unit,
    onSubmitSettings: (String) -> Unit,
    onToggleScreen: () -> Unit,
): Modifier = onKeyEvent { event ->
    when (mode) {
        is InputMode.Browsing -> when (event) {
            ArrowUp, k -> onMove(-1)
            ArrowDown, j -> onMove(1)
            Enter -> {
                if (screenMode == ScreenMode.MAIN) onSuccess()
                else {
                    val item = selectedEditorItem ?: return@onKeyEvent false
                    onModeChange(
                        InputMode.EditingItem(
                            item = item,
                            title = item.title,
                            timeout = RecurringTaskScheduler.formatEditorTime(item.scheduledTimeMinutes).lowercase().replace(" ", ""),
                            rarity = item.rarity,
                        )
                    )
                }
            }
            f -> if (screenMode == ScreenMode.MAIN) onFail() else return@onKeyEvent false
            g -> onOpenSettings()
            d -> if (screenMode == ScreenMode.EDITOR) onDelete() else return@onKeyEvent false
            s -> onSync()
            a -> if (screenMode == ScreenMode.EDITOR) onModeChange(InputMode.EditingItem(null, "", "7:00am", TaskRarity.RARE)) else return@onKeyEvent false
            e -> onToggleScreen()
            q, Escape -> exitProcess(0)
            else -> return@onKeyEvent false
        }
        is InputMode.EditingItem -> when (event) {
            ArrowUp -> {
                val nextField = when (mode.selectedField) {
                    EditorField.Title -> EditorField.Title
                    EditorField.Timeout -> EditorField.Title
                    EditorField.Rarity -> EditorField.Timeout
                    EditorField.Save -> EditorField.Rarity
                }
                onModeChange(mode.copy(selectedField = nextField, fieldEditing = false))
            }
            ArrowDown -> {
                val nextField = when (mode.selectedField) {
                    EditorField.Title -> EditorField.Timeout
                    EditorField.Timeout -> EditorField.Rarity
                    EditorField.Rarity -> EditorField.Save
                    EditorField.Save -> EditorField.Save
                }
                onModeChange(mode.copy(selectedField = nextField, fieldEditing = false))
            }
            Enter -> when {
                mode.selectedField == EditorField.Save -> {
                    if (mode.title.isNotBlank() && parseTimeout(mode.timeout) != null) {
                        onSubmitEditor(mode.item, mode.title.trim(), mode.timeout.trim(), mode.rarity)
                    }
                }
                else -> onModeChange(mode.copy(fieldEditing = !mode.fieldEditing))
            }
            Escape -> onModeChange(InputMode.Browsing)
            Backspace -> when {
                !mode.fieldEditing -> return@onKeyEvent false
                else -> onModeChange(
                    when (mode.selectedField) {
                        EditorField.Title -> mode.copy(title = mode.title.dropLast(1))
                        EditorField.Timeout -> mode.copy(timeout = mode.timeout.dropLast(1))
                        EditorField.Rarity, EditorField.Save -> mode
                    }
                )
            }
            else -> {
                if (!mode.fieldEditing) return@onKeyEvent false
                if (mode.selectedField == EditorField.Rarity) {
                    val idx = TaskRarity.entries.indexOf(mode.rarity)
                    val next = when (event) {
                        ArrowRight -> TaskRarity.entries[(idx + 1).coerceAtMost(TaskRarity.entries.lastIndex)]
                        ArrowLeft -> TaskRarity.entries[(idx - 1).coerceAtLeast(0)]
                        else -> mode.rarity
                    }
                    if (next == mode.rarity) return@onKeyEvent false
                    onModeChange(mode.copy(rarity = next))
                } else {
                    if (event.key.length != 1 || event.ctrl || event.alt) return@onKeyEvent false
                    onModeChange(
                        when (mode.selectedField) {
                            EditorField.Title -> mode.copy(title = mode.title + event.key)
                            EditorField.Timeout -> {
                                val allowed = event.key in "0123456789:apmAPM"
                                if (allowed) mode.copy(timeout = mode.timeout + event.key) else mode
                            }
                            EditorField.Rarity, EditorField.Save -> mode
                        }
                    )
                }
            }
        }
        is InputMode.EditingSettings -> when {
            event == Enter -> {
                if (mode.editing) onModeChange(mode.copy(editing = false))
                else onModeChange(mode.copy(editing = true))
            }
            event == ArrowDown || event == ArrowUp -> {
                if (mode.editing) onModeChange(mode.copy(editing = false))
                else onSubmitSettings(mode.rankTargetMmr)
            }
            event == Escape -> onModeChange(InputMode.Browsing)
            event == Backspace && mode.editing -> onModeChange(mode.copy(rankTargetMmr = mode.rankTargetMmr.dropLast(1)))
            mode.editing && event.key.length == 1 && !event.ctrl && !event.alt && event.key[0].isDigit() ->
                onModeChange(mode.copy(rankTargetMmr = mode.rankTargetMmr + event.key))
            else -> return@onKeyEvent false
        }
    }
    true
}
