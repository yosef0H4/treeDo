package com.todo.tui

import com.jakewharton.mosaic.layout.KeyEvent
import com.jakewharton.mosaic.layout.onKeyEvent
import com.jakewharton.mosaic.modifier.Modifier
import com.todo.model.DAY_ROOT_ID
import com.todo.model.NodeKind
import com.todo.model.TaskRarity
import com.todo.model.TaskTree
import com.todo.model.TodoItem
import com.todo.viewmodel.ScreenMode
import kotlin.system.exitProcess

private val Enter = KeyEvent("Enter")
private val Escape = KeyEvent("Escape")
private val Home = KeyEvent("Home")
private val Backspace = KeyEvent("Backspace")
private val ArrowUp = KeyEvent("ArrowUp")
private val k = KeyEvent("k")
private val ArrowDown = KeyEvent("ArrowDown")
private val j = KeyEvent("j")
private val ArrowLeft = KeyEvent("ArrowLeft")
private val ArrowRight = KeyEvent("ArrowRight")
private val a = KeyEvent("a")
private val s = KeyEvent("s")
private val q = KeyEvent("q")
private val e = KeyEvent("e")
private val m = KeyEvent("m")
private val f = KeyEvent("f")
private val g = KeyEvent("g")
private val x = KeyEvent("x")
private val moveUp = KeyEvent("[")
private val moveDown = KeyEvent("]")
private val p = KeyEvent("p")
private val u = KeyEvent("u")
private val r = KeyEvent("r")
private val one = KeyEvent("1")
private val two = KeyEvent("2")
private val three = KeyEvent("3")

internal fun Modifier.onTodoKeyEvent(
    mode: InputMode,
    screenMode: ScreenMode,
    selectedMainItem: TodoItem?,
    selectedEditorItem: TodoItem?,
    selectedEditorCanOpen: Boolean,
    onModeChange: (InputMode) -> Unit,
    onMove: (delta: Int) -> Unit,
    onSuccess: () -> Unit,
    onFail: () -> Unit,
    onEditorSuccess: (TodoItem) -> Unit,
    onEditorFail: (TodoItem) -> Unit,
    onDelete: () -> Unit,
    onToggleExpand: () -> Unit,
    onSync: () -> Unit,
    onSubmitEditor: (String?, TodoItem?, String, NodeKind, String, Boolean, TaskRarity?, Boolean?, String?, Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onSubmitSettings: (String) -> Unit,
    onToggleScreen: () -> Unit,
    onCreateChild: () -> Unit,
    onEditSelected: () -> Unit,
    onMoveItem: (delta: Int) -> Unit,
    editorWorldOpen: Boolean,
    onOpenWorld: () -> Unit,
    onBackWorld: () -> Unit,
    onHomeWorld: () -> Unit,
    onStartPathInput: () -> Unit,
    onSubmitPath: (String) -> Unit,
    onFocusRoot: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
): Modifier = onKeyEvent { event ->
    when (mode) {
        is InputMode.Browsing -> when (event) {
            ArrowUp, k -> onMove(-1)
            ArrowDown, j -> onMove(1)
            Enter -> {
                if (screenMode == ScreenMode.MAIN) onSuccess()
                else if (selectedEditorCanOpen) onOpenWorld()
                else onEditSelected()
            }
            f -> if (screenMode == ScreenMode.MAIN) onFail() else return@onKeyEvent false
            g -> onOpenSettings()
            s -> onSync()
            a -> if (screenMode == ScreenMode.MAIN || selectedEditorItem?.kind != NodeKind.TASK) onCreateChild() else return@onKeyEvent false
            x -> if (screenMode == ScreenMode.EDITOR) onToggleExpand() else return@onKeyEvent false
            moveUp -> if (screenMode == ScreenMode.EDITOR) onMoveItem(-1) else return@onKeyEvent false
            moveDown -> if (screenMode == ScreenMode.EDITOR) onMoveItem(1) else return@onKeyEvent false
            e -> if (screenMode == ScreenMode.EDITOR) onEditSelected() else onToggleScreen()
            m -> onToggleScreen()
            Home -> if (screenMode == ScreenMode.EDITOR && editorWorldOpen) onHomeWorld() else return@onKeyEvent false
            Escape -> if (screenMode == ScreenMode.EDITOR && editorWorldOpen) onBackWorld() else exitProcess(0)
            p -> if (screenMode == ScreenMode.EDITOR) onStartPathInput() else return@onKeyEvent false
            one -> if (screenMode == ScreenMode.EDITOR) onFocusRoot(com.todo.model.MONTH_ROOT_ID) else return@onKeyEvent false
            two -> if (screenMode == ScreenMode.EDITOR) onFocusRoot(com.todo.model.WEEK_ROOT_ID) else return@onKeyEvent false
            three -> if (screenMode == ScreenMode.EDITOR) onFocusRoot(DAY_ROOT_ID) else return@onKeyEvent false
            u -> onUndo()
            r -> onRedo()
            q -> exitProcess(0)
            else -> return@onKeyEvent false
        }
        is InputMode.EditingItem -> when (event) {
            ArrowUp -> {
                val next = when (mode.selectedField) {
                    EditorField.Title -> EditorField.Title
                    EditorField.Location -> EditorField.Title
                    EditorField.Kind -> EditorField.Location
                    EditorField.Rotation -> EditorField.Kind
                    EditorField.Timeout -> if (mode.kind == NodeKind.ROTATING_FOLDER) EditorField.Rotation else EditorField.Kind
                    EditorField.Rarity -> EditorField.Timeout
                    EditorField.Vanished -> EditorField.Rarity
                    EditorField.Save -> EditorField.Vanished
                    EditorField.Complete -> EditorField.Save
                    EditorField.Skip -> EditorField.Complete
                    EditorField.Delete -> if (mode.item?.kind == NodeKind.TASK) EditorField.Skip else EditorField.Save
                }
                onModeChange(mode.copy(selectedField = next, fieldEditing = false))
            }
            ArrowDown -> {
                val next = when (mode.selectedField) {
                    EditorField.Title -> EditorField.Location
                    EditorField.Location -> EditorField.Kind
                    EditorField.Kind -> if (mode.kind == NodeKind.ROTATING_FOLDER) EditorField.Rotation else EditorField.Timeout
                    EditorField.Rotation -> EditorField.Timeout
                    EditorField.Timeout -> EditorField.Rarity
                    EditorField.Rarity -> EditorField.Vanished
                    EditorField.Vanished -> EditorField.Save
                    EditorField.Save -> when {
                        mode.item?.kind == NodeKind.TASK -> EditorField.Complete
                        mode.item != null && mode.item.id != DAY_ROOT_ID -> EditorField.Delete
                        else -> EditorField.Save
                    }
                    EditorField.Complete -> EditorField.Skip
                    EditorField.Skip -> if (mode.item?.id != DAY_ROOT_ID) EditorField.Delete else EditorField.Skip
                    EditorField.Delete -> EditorField.Delete
                }
                onModeChange(mode.copy(selectedField = next, fieldEditing = false))
            }
            Enter -> when (mode.selectedField) {
                EditorField.Save -> {
                    val duplicate = mode.taskNames.any {
                        it.parentId == mode.parentId && it.id != mode.item?.id && TaskTree.normalizedTitle(it.title) == TaskTree.normalizedTitle(mode.title)
                    }
                    if ((TaskTree.isValidTitle(mode.title) && !duplicate) || mode.item?.id == DAY_ROOT_ID) {
                        if (mode.item != null && mode.item.kind != NodeKind.TASK && mode.kind == NodeKind.TASK && mode.hasChildren) {
                            onModeChange(InputMode.ConfirmingTaskConversion(mode))
                        } else {
                            onSubmitEditor(mode.parentId, mode.item, mode.title, mode.kind, mode.timeout, mode.hasTimeout, mode.rarity, mode.explicitVanished, mode.rotationChildId, false)
                        }
                    }
                }
                EditorField.Delete -> {
                    onDelete()
                    onModeChange(InputMode.Browsing)
                }
                EditorField.Complete -> mode.item?.takeIf { it.kind == NodeKind.TASK }?.let {
                    onEditorSuccess(it)
                    onModeChange(InputMode.Browsing)
                }
                EditorField.Skip -> mode.item?.takeIf { it.kind == NodeKind.TASK }?.let {
                    onEditorFail(it)
                    onModeChange(InputMode.Browsing)
                }
                EditorField.Location -> {
                    if (mode.fieldEditing) {
                        val tokens = mode.locationQuery.trim().split(Regex("[\\s/]+")).filter(String::isNotBlank)
                        val match = mode.locations.firstOrNull { location -> tokens.isNotEmpty() && tokens.all { location.path.contains(it, ignoreCase = true) } }
                        onModeChange(mode.copy(parentId = match?.id ?: mode.parentId, fieldEditing = false))
                    } else {
                        val path = mode.locations.firstOrNull { it.id == mode.parentId }?.path.orEmpty()
                        onModeChange(mode.copy(locationQuery = path, fieldEditing = true))
                    }
                }
                else -> onModeChange(mode.copy(fieldEditing = !mode.fieldEditing))
            }
            Escape -> onModeChange(InputMode.Browsing)
            Backspace -> {
                if (!mode.fieldEditing) return@onKeyEvent false
                onModeChange(
                    when (mode.selectedField) {
                        EditorField.Title -> mode.copy(title = mode.title.dropLast(1))
                        EditorField.Timeout -> mode.copy(timeout = mode.timeout.dropLast(1))
                        EditorField.Location -> mode.copy(locationQuery = mode.locationQuery.dropLast(1))
                        else -> mode
                    }
                )
            }
            else -> {
                if (!mode.fieldEditing) return@onKeyEvent false
                when (mode.selectedField) {
                    EditorField.Kind -> {
                        val next = when (event) {
                            ArrowRight -> NodeKind.entries[(NodeKind.entries.indexOf(mode.kind) + 1) % NodeKind.entries.size]
                            ArrowLeft -> NodeKind.entries[(NodeKind.entries.indexOf(mode.kind) - 1 + NodeKind.entries.size) % NodeKind.entries.size]
                            else -> mode.kind
                        }
                        if (mode.item?.id != DAY_ROOT_ID) onModeChange(mode.copy(kind = next))
                    }
                    EditorField.Location -> {
                        if (event.key.length == 1 && !event.ctrl && !event.alt && event.key[0] in "/_-abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 ") {
                            onModeChange(mode.copy(locationQuery = mode.locationQuery + event.key))
                        } else return@onKeyEvent false
                    }
                    EditorField.Rotation -> {
                        if (mode.rotationChildren.isEmpty()) return@onKeyEvent false
                        val index = mode.rotationChildren.indexOfFirst { it.id == mode.rotationChildId }
                        val nextIndex = when (event) {
                            ArrowRight -> (index + 1).coerceAtLeast(0) % mode.rotationChildren.size
                            ArrowLeft -> if (index <= 0) mode.rotationChildren.lastIndex else index - 1
                            else -> return@onKeyEvent false
                        }
                        onModeChange(mode.copy(rotationChildId = mode.rotationChildren[nextIndex].id))
                    }
                    EditorField.Rarity -> {
                        val entries = TaskRarity.entries
                        val idx = mode.rarity?.let(entries::indexOf) ?: -1
                        when (event) {
                            ArrowRight -> {
                                val next = if (idx == entries.lastIndex) null else entries[(idx + 1).coerceAtLeast(0)]
                                onModeChange(mode.copy(rarity = next))
                            }
                            ArrowLeft -> {
                                val next = if (idx <= 0) null else entries[idx - 1]
                                onModeChange(mode.copy(rarity = next))
                            }
                            else -> return@onKeyEvent false
                        }
                    }
                    EditorField.Vanished -> {
                        val next = when (event) {
                            // Repeating the selected label clears the explicit value back to inheritance.
                            ArrowLeft -> if (mode.explicitVanished == false && mode.item?.id != DAY_ROOT_ID) null else false
                            ArrowRight -> if (mode.explicitVanished == true && mode.item?.id != DAY_ROOT_ID) null else true
                            else -> return@onKeyEvent false
                        }
                        onModeChange(mode.copy(explicitVanished = next))
                    }
                    EditorField.Timeout -> {
                        if (event == ArrowLeft || event == ArrowRight) {
                            if (mode.item?.id != DAY_ROOT_ID) onModeChange(mode.copy(hasTimeout = !mode.hasTimeout))
                        } else if (event.key.length == 1 && !event.ctrl && !event.alt) {
                            val allowed = event.key in "0123456789:apmAPM"
                            if (allowed) onModeChange(mode.copy(timeout = mode.timeout + event.key, hasTimeout = true))
                        } else return@onKeyEvent false
                    }
                    EditorField.Title -> {
                        if (event.key.length == 1 && !event.ctrl && !event.alt) {
                            onModeChange(mode.copy(title = mode.title + event.key))
                        } else return@onKeyEvent false
                    }
                    else -> return@onKeyEvent false
                }
            }
        }
        is InputMode.ConfirmingTaskConversion -> when (event) {
            Enter -> {
                val editing = mode.editing
                onSubmitEditor(
                    editing.parentId,
                    editing.item,
                    editing.title,
                    editing.kind,
                    editing.timeout,
                    editing.hasTimeout,
                    editing.rarity,
                    editing.explicitVanished,
                    editing.rotationChildId,
                    true,
                )
                onModeChange(InputMode.Browsing)
            }
            Escape -> onModeChange(mode.editing)
            else -> return@onKeyEvent false
        }
        is InputMode.EditingPath -> when {
            event == Enter -> onSubmitPath(mode.path)
            event == Escape -> onModeChange(InputMode.Browsing)
            event == Backspace -> onModeChange(mode.copy(path = mode.path.dropLast(1), error = null))
            event.key.length == 1 && !event.ctrl && !event.alt && event.key[0] in "./_-abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 " ->
                onModeChange(mode.copy(path = mode.path + event.key, error = null))
            else -> return@onKeyEvent false
        }
        is InputMode.EditingSettings -> when {
            event == ArrowUp -> if (mode.editing) onModeChange(mode.copy(editing = false)) else {
                val next = when (mode.selectedField) {
                    SettingsField.RankTarget -> SettingsField.RankTarget
                    SettingsField.Hints -> SettingsField.RankTarget
                    SettingsField.Save -> SettingsField.Hints
                }
                onModeChange(mode.copy(selectedField = next))
            }
            event == ArrowDown -> if (mode.editing) onModeChange(mode.copy(editing = false)) else {
                val next = when (mode.selectedField) {
                    SettingsField.RankTarget -> SettingsField.Hints
                    SettingsField.Hints -> SettingsField.Save
                    SettingsField.Save -> SettingsField.Save
                }
                onModeChange(mode.copy(selectedField = next))
            }
            event == Enter && mode.selectedField == SettingsField.RankTarget ->
                if (mode.editing) onModeChange(mode.copy(editing = false)) else onModeChange(mode.copy(editing = true))
            event == Enter && mode.selectedField == SettingsField.Hints && !mode.editing ->
                onModeChange(InputMode.ViewingHints(mode.rankTargetMmr))
            event == Enter && mode.selectedField == SettingsField.Save && !mode.editing ->
                onSubmitSettings(mode.rankTargetMmr)
            event == Escape -> onModeChange(InputMode.Browsing)
            event == Backspace && mode.editing -> onModeChange(mode.copy(rankTargetMmr = mode.rankTargetMmr.dropLast(1)))
            mode.editing && event.key.length == 1 && !event.ctrl && !event.alt && event.key[0].isDigit() ->
                onModeChange(mode.copy(rankTargetMmr = mode.rankTargetMmr + event.key))
            else -> return@onKeyEvent false
        }
        is InputMode.ViewingHints -> when (event) {
            Escape, Enter -> onModeChange(InputMode.EditingSettings(mode.rankTargetMmr, selectedField = mode.selectedField))
            else -> return@onKeyEvent false
        }
    }
    true
}
