package com.todo.tui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.jakewharton.mosaic.layout.height
import com.jakewharton.mosaic.modifier.Modifier
import com.jakewharton.mosaic.ui.Color
import com.jakewharton.mosaic.ui.Column
import com.jakewharton.mosaic.ui.Row
import com.jakewharton.mosaic.ui.Spacer
import com.jakewharton.mosaic.ui.Text
import com.jakewharton.mosaic.ui.TextStyle
import com.todo.model.AppHints
import com.todo.model.DAY_ROOT_ID
import com.todo.model.DeadlineUrgency
import com.todo.model.DEFAULT_ICON
import com.todo.model.DEFAULT_DAILY_DEADLINE_MINUTES
import com.todo.model.MONTH_ROOT_ID
import com.todo.model.NodeKind
import com.todo.model.RankingSystem
import com.todo.model.RecurringTaskScheduler
import com.todo.model.TaskRarity
import com.todo.model.TaskTree
import com.todo.model.TaskReminders
import com.todo.model.TodoItem
import com.todo.model.WEEK_ROOT_ID
import com.todo.viewmodel.ScreenMode
import com.todo.viewmodel.TodoListViewModel
import com.todo.viewmodel.RotationChildUi
import com.todo.viewmodel.TaskLocationUi
import com.todo.viewmodel.TaskNameUi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val HeaderColor = Color(0x61, 0xAF, 0xEF)
private val HelpColor = Color(0x5C, 0x63, 0x70)
private val ErrorColor = Color.Red
private val AccentColor = Color(0xE5, 0xB5, 0x67)
private val WarningColor = Color(0xE0, 0xA4, 0x58)

internal sealed interface InputMode {
    data object Browsing : InputMode
    data class EditingItem(
        val parentId: String?,
        val item: TodoItem?,
        val title: String,
        val kind: NodeKind,
        val timeout: String,
        val hasTimeout: Boolean,
        val rarity: TaskRarity?,
        /** null inherits the parent value; Day always carries an explicit value. */
        val explicitVanished: Boolean?,
        val effectiveTimeout: String = "9:00pm",
        val effectiveRarity: TaskRarity = TaskRarity.RARE,
        val effectiveVanished: Boolean = false,
        val hasChildren: Boolean = false,
        val rotationChildren: List<RotationChildUi> = emptyList(),
        val rotationChildId: String? = null,
        val locations: List<TaskLocationUi> = emptyList(),
        val locationQuery: String = "",
        val quickAdd: Boolean = false,
        val taskNames: List<TaskNameUi> = emptyList(),
        val selectedField: EditorField = EditorField.Title,
        val fieldEditing: Boolean = false,
    ) : InputMode
    /** The only path that permits a populated container to become an actionable task. */
    data class ConfirmingTaskConversion(val editing: EditingItem) : InputMode
    data class EditingPath(val path: String, val error: String? = null) : InputMode
    data class EditingSettings(
        val rankTargetMmr: String,
        val selectedField: SettingsField = SettingsField.RankTarget,
        val editing: Boolean = false,
    ) : InputMode
    data class ViewingHints(
        val rankTargetMmr: String,
        val selectedField: SettingsField = SettingsField.Hints,
    ) : InputMode
}

internal enum class EditorField { Title, Location, Kind, Rotation, Timeout, Rarity, Vanished, Save, Complete, Skip, Delete }
internal enum class SettingsField { RankTarget, Hints, Save }

private data class PendingMainAction(val itemId: String, val succeeded: Boolean)
private fun rankGlyph(rank: com.todo.model.Rank): String = when (rank) {
    com.todo.model.Rank.BRONZE -> "○"
    com.todo.model.Rank.SILVER -> "◇"
    com.todo.model.Rank.GOLD -> "◆"
    com.todo.model.Rank.PLATINUM -> "⬙"
    com.todo.model.Rank.DIAMOND -> "◈"
    com.todo.model.Rank.MASTER -> "♛"
    com.todo.model.Rank.GRAND_MASTER -> "✦"
}

@Composable
fun TodoTuiApp(viewModel: TodoListViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedIndex by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf<InputMode>(InputMode.Browsing) }
    var pendingMainAction by remember { mutableStateOf<PendingMainAction?>(null) }
    var selectedItemId by remember { mutableStateOf<String?>(null) }
    val actionScope = rememberCoroutineScope()
    val mainItems = uiState.mainItems
    val editorItems = uiState.editorItems
    val currentSize = if (uiState.mode == ScreenMode.MAIN) mainItems.size else editorItems.size
    LaunchedEffect(editorItems, selectedItemId) {
        selectedItemId?.let { id ->
            editorItems.indexOfFirst { it.item.id == id }.takeIf { it >= 0 }?.let { selectedIndex = it }
        }
    }
    if (selectedIndex > currentSize - 1) selectedIndex = (currentSize - 1).coerceAtLeast(0)

    Column(
        modifier = Modifier.onTodoKeyEvent(
            mode = mode,
            screenMode = uiState.mode,
            selectedMainItem = mainItems.getOrNull(selectedIndex)?.item,
            selectedEditorItem = editorItems.getOrNull(selectedIndex)?.item,
            selectedEditorCanOpen = editorItems.getOrNull(selectedIndex)?.let { row ->
                row.canExpand || row.item.id in setOf(MONTH_ROOT_ID, WEEK_ROOT_ID, DAY_ROOT_ID)
            } == true,
            onModeChange = { mode = it },
            onMove = { delta ->
                selectedIndex = (selectedIndex + delta).coerceIn(0, (currentSize - 1).coerceAtLeast(0))
                if (uiState.mode == ScreenMode.EDITOR) selectedItemId = editorItems.getOrNull(selectedIndex)?.item?.id
            },
            onSuccess = {
                mainItems.getOrNull(selectedIndex)?.item?.let { item ->
                    if (pendingMainAction == null) {
                        pendingMainAction = PendingMainAction(item.id, succeeded = true)
                        actionScope.launch {
                            delay(1_000)
                            viewModel.markSuccess(item)
                            pendingMainAction = null
                        }
                    }
                }
            },
            onFail = {
                mainItems.getOrNull(selectedIndex)?.item?.let { item ->
                    if (pendingMainAction == null) {
                        pendingMainAction = PendingMainAction(item.id, succeeded = false)
                        actionScope.launch {
                            delay(1_000)
                            viewModel.markSkip(item)
                            pendingMainAction = null
                        }
                    }
                }
            },
            onEditorSuccess = viewModel::markSuccess,
            onEditorFail = viewModel::markSkip,
            onDelete = {
                editorItems.getOrNull(selectedIndex)?.item?.let { item ->
                    if (item.id == uiState.focusedEditorRootId) viewModel.backFocusedEditorRoot()
                    viewModel.deleteItem(item.id)
                }
            },
            onToggleExpand = { editorItems.getOrNull(selectedIndex)?.item?.let { viewModel.toggleExpanded(it.id) } },
            onSync = viewModel::sync,
            onSubmitEditor = { parentId, item, title, kind, timeout, hasTimeout, rarity, explicitVanished, rotationChildId, deleteChildren ->
                val explicitTime = if (hasTimeout) parseTimeout(timeout)?.let { (h, m) -> h * 60 + m } else null
                if (hasTimeout && explicitTime == null) return@onTodoKeyEvent
                if (item == null) {
                    val inheritedIcon = editorItems.firstOrNull { it.item.id == parentId }?.item?.icon ?: DEFAULT_ICON
                    val destination = parentId ?: DAY_ROOT_ID
                    viewModel.addItem(destination, kind, title, inheritedIcon, explicitTime, rarity, explicitVanished)
                    if ((mode as? InputMode.EditingItem)?.quickAdd == true) viewModel.rememberQuickAddParent(destination)
                }
                else viewModel.updateItem(item, parentId, title, kind, item.icon, explicitTime, rarity, explicitVanished, deleteChildren)
                if (item != null && kind == NodeKind.ROTATING_FOLDER && rotationChildId != null) {
                    viewModel.setRotationChild(item.id, rotationChildId)
                }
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
            onCreateChild = {
                if (uiState.mode == ScreenMode.MAIN) {
                    val parent = uiState.taskLocations.firstOrNull { it.id == uiState.lastQuickAddParentId }
                    mode = InputMode.EditingItem(
                        uiState.lastQuickAddParentId, null, "", NodeKind.TASK, "9:00pm", false, null, null,
                        effectiveTimeout = parent?.effectiveScheduledTimeMinutes?.let(RecurringTaskScheduler::formatEditorTime)?.lowercase()?.replace(" ", "") ?: RecurringTaskScheduler.formatEditorTime(DEFAULT_DAILY_DEADLINE_MINUTES).lowercase().replace(" ", ""),
                        effectiveRarity = parent?.effectiveRarity ?: TaskRarity.RARE,
                        effectiveVanished = parent?.effectiveVanished ?: false,
                        locations = uiState.taskLocations, quickAdd = true, taskNames = uiState.taskNames,
                    )
                } else editorItems.getOrNull(selectedIndex)?.item?.let { parent ->
                    mode = InputMode.EditingItem(
                        parentId = parent.id,
                        item = null,
                        title = "",
                        kind = NodeKind.TASK,
                        timeout = "9:00pm",
                        hasTimeout = false,
                        rarity = null,
                        explicitVanished = null,
                        effectiveTimeout = RecurringTaskScheduler.formatEditorTime(parent.effectiveScheduledTimeMinutes).lowercase().replace(" ", ""),
                        effectiveRarity = parent.effectiveRarity,
                        effectiveVanished = parent.effectiveVanished,
                        locations = uiState.taskLocations,
                        taskNames = uiState.taskNames,
                    )
                }
            },
            onEditSelected = {
                editorItems.getOrNull(selectedIndex)?.item?.let { row ->
                    mode = InputMode.EditingItem(
                        parentId = row.parentId,
                        item = row,
                        title = row.title,
                        kind = row.kind,
                        timeout = (row.explicitScheduledTimeMinutes ?: row.effectiveScheduledTimeMinutes).let(RecurringTaskScheduler::formatEditorTime).lowercase().replace(" ", ""),
                        hasTimeout = row.id == DAY_ROOT_ID || row.explicitScheduledTimeMinutes != null,
                        rarity = row.explicitRarity,
                        explicitVanished = if (row.id == DAY_ROOT_ID) row.explicitVanished ?: false else row.explicitVanished,
                        effectiveTimeout = RecurringTaskScheduler.formatEditorTime(row.effectiveScheduledTimeMinutes).lowercase().replace(" ", ""),
                        effectiveRarity = row.effectiveRarity,
                        effectiveVanished = row.effectiveVanished,
                        hasChildren = editorItems.getOrNull(selectedIndex)?.canExpand == true,
                        rotationChildren = editorItems.getOrNull(selectedIndex)?.rotationChildOptions.orEmpty(),
                        rotationChildId = editorItems.getOrNull(selectedIndex)?.selectedRotationChildId,
                        locations = uiState.taskLocations,
                        taskNames = uiState.taskNames,
                    )
                }
            },
            onMoveItem = { delta ->
                editorItems.getOrNull(selectedIndex)?.let { row ->
                    if ((delta < 0 && row.canMoveUp) || (delta > 0 && row.canMoveDown)) {
                        viewModel.moveItem(row.item.id, delta)
                    }
                }
            },
            editorWorldOpen = uiState.focusedEditorRootId != null,
            onOpenWorld = {
                editorItems.getOrNull(selectedIndex)?.takeIf { row ->
                    row.canExpand || row.item.id in setOf(MONTH_ROOT_ID, WEEK_ROOT_ID, DAY_ROOT_ID)
                }?.let { row ->
                    selectedItemId = row.item.id
                    viewModel.setFocusedEditorRoot(row.item.id)
                }
            },
            onBackWorld = {
                selectedItemId = uiState.focusedEditorRootId
                viewModel.backFocusedEditorRoot()
            },
            onHomeWorld = {
                selectedItemId = uiState.focusedEditorRootId
                viewModel.setFocusedEditorRoot(null)
            },
            onStartPathInput = { mode = InputMode.EditingPath(uiState.editorLocationPath) },
            onSubmitPath = { rawPath ->
                viewModel.navigateEditorPath(rawPath)
                mode = InputMode.Browsing
                selectedItemId = null
            },
            onFocusRoot = { rootId ->
                selectedItemId = rootId
                viewModel.setFocusedEditorRoot(rootId)
            },
            onUndo = viewModel::undo,
            onRedo = viewModel::redo,
        ),
    ) {
        Text("treeDo", textStyle = TextStyle.Bold, color = HeaderColor)
        Spacer(Modifier.height(1))
        Text("${rankGlyph(uiState.rankProgress.rank)} ${uiState.rankProgress.rank.name.replace('_', ' ')}  ${uiState.rankProgress.mmrRemaining} mmr left", color = HeaderColor)
        Text(progressBar(uiState.rankProgress.progress), color = HeaderColor)
        // Text-mode counterpart of the desktop app's rank-up ceremony: a transient banner when
        // the rank climbs (promotions only — demotions stay silent, matching the desktop app).
        var seenRank by remember { mutableStateOf(uiState.rankProgress.rank) }
        var celebratedRank by remember { mutableStateOf<com.todo.model.Rank?>(null) }
        LaunchedEffect(uiState.rankProgress.rank) {
            val rank = uiState.rankProgress.rank
            if (rank.ordinal > seenRank.ordinal) {
                celebratedRank = rank
                seenRank = rank
                delay(4_000)
                celebratedRank = null
            } else {
                seenRank = rank
            }
        }
        celebratedRank?.let { promoted ->
            Text(
                "${rankGlyph(promoted)}  R A N K   U P  —  ${promoted.name.replace('_', ' ')}  ${rankGlyph(promoted)}",
                textStyle = TextStyle.Bold,
                color = AccentColor,
            )
        }
        Spacer(Modifier.height(1))

        when (val currentMode = mode) {
            is InputMode.EditingItem -> renderEditorForm(currentMode)
            is InputMode.ConfirmingTaskConversion -> renderTaskConversionWarning(currentMode.editing)
            is InputMode.EditingPath -> {
                Text("Go to path", textStyle = TextStyle.Bold, color = HeaderColor)
                Text("path: ${currentMode.path}", textStyle = TextStyle.Invert)
                currentMode.error?.let { Text(it, color = ErrorColor) }
            }
            is InputMode.EditingSettings -> {
                Text("Settings", textStyle = TextStyle.Bold, color = HeaderColor)
                Text(
                    "rank target mmr: ${currentMode.rankTargetMmr}",
                    textStyle = if (currentMode.selectedField == SettingsField.RankTarget) TextStyle.Invert else TextStyle.Unspecified,
                )
                Text("hints", textStyle = if (currentMode.selectedField == SettingsField.Hints) TextStyle.Invert else TextStyle.Unspecified)
                Text("save", textStyle = if (currentMode.selectedField == SettingsField.Save) TextStyle.Invert else TextStyle.Unspecified)
            }
            is InputMode.ViewingHints -> {
                Text("Hints", textStyle = TextStyle.Bold, color = HeaderColor)
                AppHints.all.forEach { Text("- $it", color = HelpColor) }
            }
            InputMode.Browsing -> {
                val rowsEmpty = if (uiState.mode == ScreenMode.MAIN) mainItems.isEmpty() else editorItems.isEmpty()
                if (rowsEmpty) {
                    Text(if (uiState.mode == ScreenMode.EDITOR) "No items. Press 'a' to add one." else "No tasks.", color = HelpColor)
                } else if (uiState.mode == ScreenMode.MAIN) {
                    mainItems.forEachIndexed { index, row ->
                        val action = pendingMainAction?.takeIf { it.itemId == row.item.id }
                        row.parentTitle?.let { parentTitle ->
                            Text(
                                "  ${listOfNotNull(row.parentIcon?.takeIf(String::isNotBlank), parentTitle).joinToString(" ")}",
                                color = HelpColor,
                            )
                        }
                        Row {
                            Text(
                                "${if (index == selectedIndex) "> " else "  "}${row.item.title}${if (row.item.effectiveVanished) " ☄" else ""}  ",
                                textStyle = TextStyle.Unspecified,
                                color = rarityColor(row.rarityToken),
                            )
                            if (action != null) {
                                Text(if (action.succeeded) "completed" else "skipped", color = rarityColor(row.rarityToken))
                            } else {
                                Text(row.countdown, color = deadlineColor(row.deadlineUrgency))
                                Text("  ${row.basePoints}pts  ${row.rarityLabel}", color = rarityColor(row.rarityToken))
                            }
                        }
                    }
                } else {
                    Text("Location: ${uiState.editorLocationPath}", color = HelpColor)
                    uiState.editorPathError?.let { Text(it, color = ErrorColor) }
                    editorItems.forEachIndexed { index, row ->
                        val indent = "  ".repeat(row.depth)
                        val glyph = when {
                            row.canExpand && row.item.isExpanded -> "▲"
                            row.canExpand -> "▶"
                            row.isLeafTask -> "•"
                            else -> "•"
                        }
                        val descendantTitle = if (row.item.isDayRoot) uiState.currentTaskTitle else row.currentDescendantTitle
                        val annotation = if ((!row.item.isExpanded || row.item.kind == NodeKind.ROTATING_FOLDER) && descendantTitle != null) " · $descendantTitle" else ""
                        val rotationSlot = row.rotationSlotIndex?.let { slot -> " [$slot]" } ?: ""
                        val nodeType = when {
                            row.item.kind == NodeKind.ROTATING_FOLDER -> "R"
                            row.item.kind == NodeKind.FOLDER -> "F"
                            row.item.kind == NodeKind.TASK_FOLDER -> "TF"
                            else -> "T"
                        }
                        val completed = if (row.isCompleted) "✓ " else ""
                        Row {
                            Text(
                                "${if (index == selectedIndex) "> " else "  "}$indent$glyph $completed${row.item.title}${if (row.item.effectiveVanished) " ☄" else ""} [$nodeType]$rotationSlot$annotation  ${RecurringTaskScheduler.formatEditorTime(if (row.item.kind == NodeKind.ROTATING_FOLDER) row.currentDescendantScheduledTimeMinutes ?: row.item.effectiveScheduledTimeMinutes else row.item.effectiveScheduledTimeMinutes)}  ${row.basePoints}pts  ${row.rarityLabel}",
                                textStyle = TextStyle.Unspecified,
                                color = if (row.isCompleted) HelpColor else rarityColor(row.rarityToken),
                            )
                            if (row.showEmptyTaskFolderWarning) {
                                Text(
                                    if (row.item.kind == NodeKind.ROTATING_FOLDER) "  ⚠ selected slot has no task" else "  ⚠ add tasks or remove folder",
                                    color = WarningColor,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(1))
        when (val current = mode) {
            is InputMode.EditingItem -> {
                val prompt = if (current.fieldEditing && current.selectedField == EditorField.Vanished) {
                    "← Repeat  → Vanished  press selected choice again to inherit  Enter done  ↑/↓ leave field"
                } else if (current.fieldEditing && current.selectedField == EditorField.Rarity) {
                    "→ next rarity  ← previous rarity  Enter done  ↑/↓ leave field"
                } else if (current.fieldEditing) {
                    "Type text  Enter done  ↑/↓ leave field"
                } else {
                    "↑/↓ select  Enter edit  Save row submits  Delete row removes"
                }
                Text(prompt, color = HelpColor, textStyle = TextStyle.Italic)
            }
            is InputMode.ConfirmingTaskConversion -> Text(
                "Enter deletes all children and converts  Esc returns to editing",
                color = WarningColor,
                textStyle = TextStyle.Italic,
            )
            is InputMode.EditingPath -> Text(
                "Type path  Enter jump  Esc cancel",
                color = HelpColor,
                textStyle = TextStyle.Italic,
            )
            is InputMode.EditingSettings -> Text(
                if (current.editing) "Digits only  Enter done  Esc cancels" else "↑/↓ select  Enter choose  Esc cancels",
                color = HelpColor,
                textStyle = TextStyle.Italic,
            )
            is InputMode.ViewingHints -> Text(
                "Esc closes hints",
                color = HelpColor,
                textStyle = TextStyle.Italic,
            )
            InputMode.Browsing -> Text(
                if (uiState.mode == ScreenMode.MAIN) "↑/k ↓/j move  a quick add  e switch  Enter success  f skip  u undo  r redo  g settings  s sync  q quit"
                else "↑/k ↓/j select  Enter open folder/edit task  Esc up  Home root  p path  1 month 2 week 3 day  a add child  x expand  u undo  r redo  m switch  q quit",
                color = HelpColor,
                textStyle = TextStyle.Italic,
            )
        }
        uiState.error?.let { Text("Error: $it", textStyle = TextStyle.Bold, color = ErrorColor) }
    }
}

@Composable
private fun renderEditorForm(editing: InputMode.EditingItem) {
    val isRoot = editing.item?.id == DAY_ROOT_ID
    Text(if (editing.item == null) "Add item" else "Edit item", textStyle = TextStyle.Bold, color = HeaderColor)
    Text("title: ${editing.title}", textStyle = if (editing.selectedField == EditorField.Title) TextStyle.Invert else TextStyle.Unspecified)
    if (editing.item?.id != DAY_ROOT_ID) TaskTree.titleValidationError(editing.title)?.let { Text("  ⚠ $it", color = ErrorColor) }
    if (editing.item?.id != DAY_ROOT_ID && editing.taskNames.any {
            it.parentId == editing.parentId && it.id != editing.item?.id && TaskTree.normalizedTitle(it.title) == TaskTree.normalizedTitle(editing.title)
        }) Text("  ⚠ That location already has an item with this name", color = ErrorColor)
    Text(
        "location: ${if (editing.selectedField == EditorField.Location && editing.fieldEditing) editing.locationQuery else editing.locations.firstOrNull { it.id == editing.parentId }?.path ?: "daily"}",
        textStyle = if (editing.selectedField == EditorField.Location) TextStyle.Invert else TextStyle.Unspecified,
    )
    if (editing.selectedField == EditorField.Location && editing.fieldEditing) {
        val tokens = editing.locationQuery.trim().split(Regex("[\\s/]+")).filter(String::isNotBlank)
        editing.locations.filter { location -> tokens.isEmpty() || tokens.all { location.path.contains(it, ignoreCase = true) } }
            .take(3).forEach { Text("  → ${it.path}", color = HelpColor) }
    }
    Text(
        "kind: ${editing.kind.name.lowercase().replace('_', ' ')}",
        textStyle = if (editing.selectedField == EditorField.Kind) TextStyle.Invert else TextStyle.Unspecified,
    )
    Text(
        when (editing.kind) {
            NodeKind.TASK -> "  earns or loses points"
            NodeKind.TASK_FOLDER -> "  groups scored tasks"
            NodeKind.FOLDER -> "  organize only"
            NodeKind.ROTATING_FOLDER -> "  one child active at a time"
        },
        color = HelpColor,
    )
    if (editing.kind == NodeKind.ROTATING_FOLDER) {
        val selected = editing.rotationChildren.firstOrNull { it.id == editing.rotationChildId }?.title
        Text(
            "current rotation: ${selected ?: if (editing.rotationChildren.isEmpty()) "⚠ add a child first" else "none"}",
            textStyle = if (editing.selectedField == EditorField.Rotation) TextStyle.Invert else TextStyle.Unspecified,
            color = if (editing.rotationChildren.isEmpty()) WarningColor else Color.Unspecified,
        )
    }
    Row {
        Text(
            "deadline: ${if (editing.hasTimeout) editing.timeout else editing.effectiveTimeout}",
            textStyle = if (editing.selectedField == EditorField.Timeout) TextStyle.Invert else TextStyle.Unspecified,
            color = if (!editing.hasTimeout && !isRoot) AccentColor else Color.Unspecified,
        )
        if (!editing.hasTimeout && !isRoot) Text(" inherited", color = AccentColor)
    }
    Text("  miss deadline: points lost", color = HelpColor)
    Text("reminders: ${editing.item?.effectiveReminderOffsetsMinutes?.joinToString(" ") { TaskReminders.format(it) } ?: "inherited"}", color = HelpColor)
    Row {
        Text("rarity: ", textStyle = if (editing.selectedField == EditorField.Rarity) TextStyle.Invert else TextStyle.Unspecified)
        TaskRarity.entries.forEachIndexed { index, rarity ->
            val selected = rarity == (editing.rarity ?: editing.effectiveRarity)
            if (selected) Text("[", color = AccentColor)
            Text(RankingSystem.rarityLabel(rarity), color = if (editing.rarity == null && selected && !isRoot) AccentColor else rarityColor(rarity.name))
            if (selected) Text("]", color = AccentColor)
            if (index != TaskRarity.entries.lastIndex) Text(" ")
        }
        if (!isRoot && editing.rarity == null) Text(" inherited", color = AccentColor)
    }
    Text(if ((editing.rarity ?: editing.effectiveRarity) == TaskRarity.COMMON) "  reminder — no points" else "  more rare = more points", color = HelpColor)
    Row {
        Text("vanished: ", textStyle = if (editing.selectedField == EditorField.Vanished) TextStyle.Invert else TextStyle.Unspecified)
        val repeatSelected = (editing.explicitVanished ?: editing.effectiveVanished) == false
        val vanishedSelected = editing.explicitVanished ?: editing.effectiveVanished
        if (repeatSelected) Text("[", color = AccentColor)
        Text("Repeat")
        if (repeatSelected) Text("]", color = AccentColor)
        Text(" ")
        if (vanishedSelected) Text("[", color = AccentColor)
        Text("Vanished")
        if (vanishedSelected) Text("]", color = AccentColor)
        if (!isRoot && editing.explicitVanished == null) Text(" inherited", color = AccentColor)
    }
    Text(if (editing.explicitVanished ?: editing.effectiveVanished) "  disappears after outcome" else "  repeats after outcome", color = HelpColor)
    Text("save", textStyle = if (editing.selectedField == EditorField.Save) TextStyle.Invert else TextStyle.Unspecified)
    if (editing.item?.kind == NodeKind.TASK) {
        Text("complete", textStyle = if (editing.selectedField == EditorField.Complete) TextStyle.Invert else TextStyle.Unspecified, color = AccentColor)
        Text("skip", textStyle = if (editing.selectedField == EditorField.Skip) TextStyle.Invert else TextStyle.Unspecified, color = WarningColor)
    }
    if (!isRoot && editing.item != null) {
        Text("delete", textStyle = if (editing.selectedField == EditorField.Delete) TextStyle.Invert else TextStyle.Unspecified, color = ErrorColor)
    }
}

@Composable
private fun renderTaskConversionWarning(editing: InputMode.EditingItem) {
    Text("Convert to task?", textStyle = TextStyle.Bold, color = WarningColor)
    Text("${editing.title} has children.", color = WarningColor)
    Text("Converting it to a task will permanently delete every child beneath it.", color = WarningColor)
    Text("Enter confirm  Esc cancel", color = HelpColor)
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

private fun deadlineColor(urgency: DeadlineUrgency): Color = when (urgency) {
    DeadlineUrgency.CALM -> HelpColor
    DeadlineUrgency.READY -> Color(0x6F, 0xBF, 0x8B)
    DeadlineUrgency.CAUTION -> Color(0xE6, 0xC6, 0x5C)
    DeadlineUrgency.WARNING -> WarningColor
    DeadlineUrgency.DANGER -> ErrorColor
}
