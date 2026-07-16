package com.todo.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.tabler.Tabler
import com.composables.icons.tabler.outline.ArrowBackUp
import com.composables.icons.tabler.outline.ArrowForwardUp
import com.composables.icons.tabler.outline.Crown
import com.composables.icons.tabler.outline.Diamond
import com.composables.icons.tabler.outline.Diamonds
import com.composables.icons.tabler.outline.Check
import com.composables.icons.tabler.outline.Folder
import com.composables.icons.tabler.outline.Hierarchy
import com.composables.icons.tabler.outline.Medal
import com.composables.icons.tabler.outline.Repeat
import com.composables.icons.tabler.outline.ShieldStar
import com.composables.icons.tabler.outline.Sparkles
import com.composables.icons.tabler.outline.Ghost
import com.composables.icons.tabler.outline.Trophy
import com.todo.model.AppHints
import com.todo.model.DAY_ROOT_ID
import com.todo.model.DEFAULT_DAILY_DEADLINE_MINUTES
import com.todo.model.MONTH_ROOT_ID
import com.todo.model.RootCadence
import com.todo.model.WEEK_ROOT_ID
import com.todo.model.DEFAULT_ICON
import com.todo.model.NodeKind
import com.todo.model.Rank
import com.todo.model.RankProgress
import com.todo.model.RankingSystem
import com.todo.model.RecurringTaskScheduler
import com.todo.model.TaskRarity
import com.todo.model.TaskReminders
import com.todo.model.TaskTree
import com.todo.model.TodoItem
import com.todo.sound.LocalSoundEffects
import com.todo.sound.SoundEffects
import com.todo.sound.SoundId
import com.todo.ui.theme.RailColors
import com.todo.ui.theme.RailEditorTokens
import com.todo.ui.theme.RailOceanBackground
import com.todo.ui.theme.RailRankAmbience
import com.todo.ui.theme.elementScrim
import com.todo.ui.theme.railEmojiFamily
import com.todo.ui.theme.railDeadlineColor
import com.todo.ui.theme.railMonoFamily
import com.todo.ui.theme.railRarityColor
import com.todo.ui.theme.railSansFamily
import com.todo.ui.theme.railSerifFamily
import com.todo.viewmodel.EditorTaskUi
import com.todo.viewmodel.BASE_EDITOR_WORLD_KEY
import com.todo.viewmodel.MainTaskUi
import com.todo.viewmodel.ScreenMode
import com.todo.viewmodel.UiState
import com.todo.viewmodel.TaskLocationUi
import com.todo.viewmodel.TaskNameUi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    val icon: String,
    val kind: NodeKind,
    val explicitMinutes: Int?,
    val explicitDay: Int?,
    val cadence: RootCadence,
    val explicitRarity: TaskRarity?,
    val explicitVanished: Boolean?,
    val effectiveMinutes: Int,
    val effectiveRarity: TaskRarity,
    val effectiveVanished: Boolean,
    val explicitReminderOffsetsMinutes: List<Int>? = item?.explicitReminderOffsetsMinutes,
    val effectiveReminderOffsetsMinutes: List<Int> = item?.effectiveReminderOffsetsMinutes ?: emptyList(),
    val hasChildren: Boolean = false,
    val rotationChildren: List<com.todo.viewmodel.RotationChildUi> = emptyList(),
    val selectedRotationChildId: String? = null,
)

private sealed class RailSheet {
    data class Edit(val state: EditorDialogState, val quickAdd: Boolean = false) : RailSheet()
    object Settings : RailSheet()
    object Hints : RailSheet()
}

private val RailDarkScheme = darkColorScheme(
    primary = RailColors.green,
    onPrimary = RailColors.bg,
    background = RailColors.bg,
    onBackground = RailColors.text,
    surface = RailColors.sheet,
    onSurface = RailColors.text,
    surfaceVariant = RailColors.field,
    onSurfaceVariant = RailColors.dim,
    outline = RailColors.fieldBorder,
    error = RailColors.danger,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(
    uiState: UiState,
    config: TodoPlatformUiConfig,
    onSync: () -> Unit,
    onToggleMode: () -> Unit,
    onMarkSuccess: (TodoItem) -> Unit,
    onMarkSkip: (TodoItem) -> Unit,
    onToggleExpanded: (String) -> Unit,
    onAddItem: (String, NodeKind, String, String, Int?, TaskRarity?, Boolean?, Int?, List<Int>?) -> Unit,
    onUpdateItem: (TodoItem, String?, String, NodeKind, String, Int?, TaskRarity?, Boolean?, Boolean, Int?, List<Int>?) -> Unit,
    onDeleteItem: (String) -> Unit,
    onMoveItem: (String, Int) -> Unit,
    onSetRotationChild: (String, String) -> Unit,
    onUpdateRankTargetMmr: (Int) -> Unit,
    onUpdatePerformanceMode: (Boolean) -> Unit,
    onUpdateDeadlineResultNotifications: (Boolean) -> Unit = {},
    onUpdateSoundEnabled: (Boolean) -> Unit = {},
    onUpdateSoundVolume: (Float) -> Unit = {},
    onRememberQuickAddParent: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSetFocusedEditorRoot: (String?) -> Unit,
    onNavigateEditorPath: (String) -> Unit,
    openTimePicker: ((currentMinutes: Int, onSelected: (Int) -> Unit) -> Unit)? = null,
) {
    var activeSheet by remember { mutableStateOf<RailSheet?>(null) }
    var worldStack by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val sans = railSansFamily()
    val serif = railSerifFamily()
    val mono = railMonoFamily()
    val perfMode = uiState.settings.performanceMode
    val effects = remember { RailEffects() }
    val sfx = LocalSoundEffects.current

    val currentRank = uiState.rankProgress.rank
    val rankAccent = rankAccent(currentRank)
    val rankIntensity = currentRank.ordinal / (Rank.entries.size - 1).toFloat()
    // Fire the promotion ceremony only when the rank actually climbs (never on first frame, never
    // on a demotion). `seenRank` starts at the current rank, so the initial keyed run is a no-op.
    var seenRank by remember { mutableStateOf(currentRank) }
    var ceremonyRank by remember { mutableStateOf<Rank?>(null) }
    LaunchedEffect(currentRank) {
        if (currentRank.ordinal > seenRank.ordinal) ceremonyRank = currentRank
        seenRank = currentRank
    }

    MaterialTheme(colorScheme = RailDarkScheme) {
        Box(Modifier.fillMaxSize().background(RailColors.bg)) {
            RailOceanBackground(Modifier.fillMaxSize(), animated = !perfMode)
            // The rank's presence, layered over the ocean without altering it — stronger the
            // higher the rank. Static-only in performance mode.
            RailRankAmbience(rankAccent, rankIntensity, Modifier.fillMaxSize(), animated = !perfMode)
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f)) {
                if (uiState.mode == ScreenMode.MAIN) {
                    RailMainOverview(
                        uiState,
                        onMarkSuccess,
                        onMarkSkip,
                        onOpenRoot = { rootId -> worldStack = emptyList(); onSetFocusedEditorRoot(rootId); onToggleMode() },
                        onOpenBaseEditor = { worldStack = emptyList(); onSetFocusedEditorRoot(null); onToggleMode() },
                        serif = serif,
                        sans = sans,
                        mono = mono,
                        effects = if (perfMode) null else effects,
                    )
                } else {
                    RailEditorWorldPager(
                        uiState = uiState,
                        worldStack = worldStack,
                        onWorldStackChange = { next ->
                            worldStack = next
                            onSetFocusedEditorRoot(next.lastOrNull())
                        },
                        onNavigateEditorPath = onNavigateEditorPath,
                        onToggleExpanded = onToggleExpanded,
                        onAddChild = { parent ->
                            activeSheet = RailSheet.Edit(EditorDialogState(parent.item.id, null, "", parent.item.icon, NodeKind.TASK, null, parent.item.effectiveScheduledDay, parent.cadence, null, null, parent.item.effectiveScheduledTimeMinutes, parent.item.effectiveRarity, parent.item.effectiveVanished))
                        },
                        onDelete = onDeleteItem,
                        onEdit = { row ->
                            val item = row.item
                            activeSheet = RailSheet.Edit(
                                EditorDialogState(
                                    parentId = item.parentId,
                                    item = item,
                                    title = item.title,
                                    icon = item.icon,
                                    kind = item.kind,
                                    explicitMinutes = item.explicitScheduledTimeMinutes,
                                    explicitDay = item.explicitScheduledDay,
                                    cadence = row.cadence,
                                    explicitRarity = item.explicitRarity,
                                    explicitVanished = item.explicitVanished,
                                    effectiveMinutes = item.effectiveScheduledTimeMinutes,
                                    effectiveRarity = item.effectiveRarity,
                                    effectiveVanished = item.effectiveVanished,
                                    hasChildren = row.hasChildren,
                                    rotationChildren = row.rotationChildOptions,
                                    selectedRotationChildId = row.selectedRotationChildId,
                                ),
                            )
                        },
                        serif = serif,
                        sans = sans,
                        mono = mono,
                        onMoveItem = onMoveItem,
                    )
                }
                }
                RailBottomBar(
                    uiState = uiState,
                    onSync = onSync,
                    onSettings = { activeSheet = RailSheet.Settings },
                    onToggleMode = onToggleMode,
                    onBackWorld = if (uiState.mode == ScreenMode.EDITOR && worldStack.isNotEmpty()) {
                        {
                            val next = worldStack.dropLast(1)
                            worldStack = next
                            onSetFocusedEditorRoot(next.lastOrNull())
                        }
                    } else null,
                    onHomeWorld = if (uiState.mode == ScreenMode.EDITOR && worldStack.isNotEmpty()) {
                        {
                            worldStack = emptyList()
                            onSetFocusedEditorRoot(null)
                        }
                    } else null,
                    onQuickAdd = {
                        val parent = uiState.taskLocations.firstOrNull { it.id == uiState.lastQuickAddParentId }
                            ?: uiState.taskLocations.firstOrNull { it.id == DAY_ROOT_ID }
                        val parentId = parent?.id ?: DAY_ROOT_ID
                        val cadence = when {
                            parent?.path?.startsWith("monthly") == true -> RootCadence.MONTHLY
                            parent?.path?.startsWith("weekly") == true -> RootCadence.WEEKLY
                            else -> RootCadence.DAILY
                        }
                        activeSheet = RailSheet.Edit(EditorDialogState(parentId, null, "", parent?.icon ?: DEFAULT_ICON, NodeKind.TASK, null, null, cadence, null, null, parent?.effectiveScheduledTimeMinutes ?: DEFAULT_DAILY_DEADLINE_MINUTES, parent?.effectiveRarity ?: TaskRarity.RARE, parent?.effectiveVanished ?: false), quickAdd = true)
                    },
                    onUndo = onUndo,
                    onRedo = onRedo,
                )
            }
            // In performance mode the overlay (and its frame loop) is never composed at all.
            if (!perfMode) CompletionEffectOverlay(effects.completion, Modifier.fillMaxSize())
            // Promotion ceremony: composed only while a rank-up is playing, then clears itself.
            ceremonyRank?.let { promoted ->
                RankUpCeremony(
                    rank = promoted,
                    accent = rankAccent(promoted),
                    intensity = promoted.ordinal / (Rank.entries.size - 1).toFloat(),
                    animated = !perfMode,
                    onDone = { ceremonyRank = null },
                )
            }
        }

        // A deletion or kind change can invalidate the focused root. The view model falls back
        // to the base projection; mirror that recovery in the local navigation stack.
        LaunchedEffect(uiState.focusedEditorRootId) {
            val activeRoot = uiState.focusedEditorRootId
            worldStack = when {
                activeRoot == null -> emptyList()
                else -> worldStack.indexOf(activeRoot).takeIf { it >= 0 }
                    ?.let { worldStack.take(it + 1) }
                    ?: listOf(activeRoot)
            }
        }

        when (val sheet = activeSheet) {
            is RailSheet.Edit -> RailEditSheet(
                state = sheet.state,
                locations = uiState.taskLocations,
                taskNames = uiState.taskNames,
                timeInputMode = config.timeInputMode,
                openTimePicker = openTimePicker,
                onDismiss = { activeSheet = null },
                onDelete = { item ->
                    item?.let {
                        if (it.id == worldStack.lastOrNull()) {
                            worldStack = worldStack.dropLast(1)
                            onSetFocusedEditorRoot(worldStack.lastOrNull())
                        }
                        onDeleteItem(it.id)
                    }
                    activeSheet = null
                },
                onMarkSuccess = { item ->
                    sfx.play(SoundId.COMPLETE_POP)
                    onMarkSuccess(item)
                    activeSheet = null
                },
                onMarkSkip = { item ->
                    sfx.play(SoundId.SKIP, gain = 0.8f)
                    onMarkSkip(item)
                    activeSheet = null
                },
                onConfirm = { parentId, item, title, icon, kind, explicitMinutes, explicitRarity, explicitVanished, explicitDay, explicitReminders, rotationChildId, deleteChildren ->
                    if (item == null) {
                        val destination = parentId ?: DAY_ROOT_ID
                        onAddItem(destination, kind, title, icon, explicitMinutes, explicitRarity, explicitVanished, explicitDay, explicitReminders)
                        if (sheet.quickAdd) onRememberQuickAddParent(destination)
                    }
                    else onUpdateItem(item, parentId, title, kind, icon, explicitMinutes, explicitRarity, explicitVanished, deleteChildren, explicitDay, explicitReminders)
                    if (item != null && kind == NodeKind.ROTATING_FOLDER && rotationChildId != null) {
                        onSetRotationChild(item.id, rotationChildId)
                    }
                    activeSheet = null
                },
                sans = sans,
                mono = mono,
            )
            is RailSheet.Settings -> RailSettingsSheet(
                rankTargetMmr = uiState.settings.rankTargetMmr,
                performanceMode = uiState.settings.performanceMode,
                showDeadlineResultNotifications = uiState.settings.showDeadlineResultNotifications,
                soundEnabled = uiState.settings.soundEnabled,
                soundVolume = uiState.settings.soundVolume,
                onUpdatePerformanceMode = onUpdatePerformanceMode,
                onUpdateDeadlineResultNotifications = onUpdateDeadlineResultNotifications,
                onUpdateSoundEnabled = onUpdateSoundEnabled,
                onUpdateSoundVolume = onUpdateSoundVolume,
                onDismiss = { activeSheet = null },
                onSave = {
                    onUpdateRankTargetMmr(it)
                    activeSheet = null
                },
                onOpenHints = { activeSheet = RailSheet.Hints },
                sans = sans,
            )
            is RailSheet.Hints -> RailHintsSheet(onDismiss = { activeSheet = null }, sans = sans)
            null -> Unit
        }
    }
}

@Composable
private fun RailEditorPathInput(path: String, error: String?, onSubmit: (String) -> Unit) {
    var text by remember(path) { mutableStateOf(path) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text("Path") },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSubmit(text) }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        colors = railFieldColors(),
    )
}

/** Main-screen views: the merged nearest-deadline list, plus one view per cadence root. */
private data class MainView(val key: String, val title: String, val rootId: String?)

// The main projection surfaces at most four leaves; reserving that many baseline slots keeps the
// switcher in a predictable thumb zone instead of drifting with the task count.
//
// This is deliberately a *minimum*, rather than a fixed height. A main row contains parent,
// title, and deadline/points text, so it must be allowed to grow with the user's font scale.
// Keeping the slot and its content on this one shared modifier prevents empty cadence lanes and
// task rows from falling out of alignment without ever clipping the task metadata.
private const val MAIN_VISIBLE_ROWS = 4
private val MAIN_ROW_MIN_HEIGHT = 80.dp

private fun Modifier.mainRowSlot(): Modifier =
    fillMaxWidth().heightIn(min = MAIN_ROW_MIN_HEIGHT)

private val MAIN_VIEWS = listOf(
    MainView("next", "Next", null),
    MainView("daily", "Daily", DAY_ROOT_ID),
    MainView("weekly", "Weekly", WEEK_ROOT_ID),
    MainView("monthly", "Monthly", MONTH_ROOT_ID),
)

/**
 * One view at a time: the rank ring keeps the low-frequency top zone, while the horizontal view
 * switcher and task list sit low in thumb reach. The list occupies a fixed-height slot with rows
 * anchored to its bottom, so the switcher stays in one place no matter how many tasks are showing.
 * The default "Next" view is the nearest-deadline leaves across the whole tree, so the screen
 * answers "what's next" without picking a cadence bucket first.
 */
@Composable
private fun RailMainOverview(uiState: UiState, onMarkSuccess: (TodoItem) -> Unit, onMarkSkip: (TodoItem) -> Unit, onOpenRoot: (String) -> Unit, onOpenBaseEditor: () -> Unit, serif: FontFamily, sans: FontFamily, mono: FontFamily, effects: RailEffects?) {
    var selectedView by rememberSaveable { mutableStateOf(MAIN_VIEWS.first().key) }
    val view = MAIN_VIEWS.first { it.key == selectedView }
    val rows = if (view.rootId == null) uiState.sharedItems else uiState.rootMainItems[view.rootId].orEmpty()
    Column(Modifier.fillMaxSize()) {
        RailRankModule(uiState.rankProgress, serif, mono, effects)
        Spacer(Modifier.weight(1f))
        RailMainViewSwitcher(selectedView, view.rootId, mono, onSelect = { selectedView = it }, onOpenRoot = onOpenRoot, onOpenBaseEditor = onOpenBaseEditor)
        Column(
            // Four baseline slots keep the mode rail and task controls stationary while switching
            // between cadence views. A row may grow for accessibility text sizing. Only unused
            // lanes are framed, so the marker cannot obscure task content while empty capacity
            // still reads as intentional.
            Modifier.fillMaxWidth().heightIn(min = MAIN_ROW_MIN_HEIGHT * MAIN_VISIBLE_ROWS).padding(bottom = 8.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            val slots = List((MAIN_VISIBLE_ROWS - rows.size).coerceAtLeast(0)) { null } + rows
            slots.forEachIndexed { index, row ->
                key(row?.let { "${view.key}:${it.item.id}:${it.item.nextDueAt}" } ?: "${view.key}:empty:$index") {
                    if (row == null) RailReservedFocusSlot()
                    else RailMainSwipeRow(row, onMarkSuccess, onMarkSkip, serif, sans, mono, effects)
                }
            }
        }
    }
}

@Composable
private fun RailReservedFocusSlot() {
    Box(
        Modifier
            .mainRowSlot()
            .padding(horizontal = 12.dp)
            .background(RailColors.rail.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
            .border(1.5.dp, RailColors.faint.copy(alpha = 0.90f), RoundedCornerShape(10.dp)),
    )
}

/** Horizontal view switcher beneath the rank ring; the active view's tree gets an edit affordance. */
@Composable
private fun RailMainViewSwitcher(selectedKey: String, selectedRootId: String?, mono: FontFamily, onSelect: (String) -> Unit, onOpenRoot: (String) -> Unit, onOpenBaseEditor: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MAIN_VIEWS.forEach { view ->
            val selected = view.key == selectedKey
            Text(
                view.title.lowercase(),
                color = if (selected) RailColors.text else RailColors.faint,
                fontFamily = mono,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSelect(view.key) }
                    .background(if (selected) RailColors.rail.copy(alpha = 0.55f) else Color.Transparent, RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = { selectedRootId?.let(onOpenRoot) ?: onOpenBaseEditor() }) {
            Icon(Icons.Default.Edit, "Edit tree", tint = RailColors.dim)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RailMainSwipeRow(
    row: MainTaskUi,
    onMarkSuccess: (TodoItem) -> Unit,
    onMarkSkip: (TodoItem) -> Unit,
    serif: FontFamily,
    sans: FontFamily,
    mono: FontFamily,
    effects: RailEffects?,
) {
    var pendingOutcome by remember(row.item.id, row.item.nextDueAt) { mutableStateOf<SwipeToDismissBoxValue?>(null) }
    // Written on every placement, read only at the moment of completion — never stale.
    var rowCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val density = LocalDensity.current.density
    val rarityColor = railRarityColor(row.rarityToken)
    val sfx = LocalSoundEffects.current
    val dismissState = rememberSwipeToDismissBoxState()
    // Keyed on the settled anchor only. pendingOutcome must NOT be a key: it is written below,
    // and keying on it restarts this effect mid-delay, cancelling the commit it was about to make.
    LaunchedEffect(dismissState.currentValue) {
        val value = dismissState.currentValue
        if (value == SwipeToDismissBoxValue.Settled || pendingOutcome != null) return@LaunchedEffect
        // Commit only after the drag settles at an enabled anchor, then lock the row until the
        // occurrence is replaced. This replaces the deprecated transition-veto callback.
        val completionOrigin = if (value == SwipeToDismissBoxValue.StartToEnd) effects?.completionOrigin(rowCoordinates) else null
        pendingOutcome = value
        when (value) {
            SwipeToDismissBoxValue.StartToEnd -> {
                sfx.play(SoundId.COMPLETE_POP)
                if (effects != null && completionOrigin != null) {
                    effects.launchCompletion(completionOrigin, rarityColor, density, completionParticleCount(row.basePoints))
                    delay(COMPLETION_COMMIT_DELAY_MILLIS)
                }
                onMarkSuccess(row.item)
            }
            SwipeToDismissBoxValue.EndToStart -> {
                sfx.play(SoundId.SKIP, gain = 0.8f)
                delay(1_000)
                onMarkSkip(row.item)
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }
    SwipeToDismissBox(
        state = dismissState,
        // Crossing either threshold commits exactly one outcome. Lock the anchored drag until
        // that occurrence is replaced so the pending task cannot be pulled/spammed repeatedly.
        gesturesEnabled = pendingOutcome == null,
        backgroundContent = {
            val reveal by animateColorAsState(
                when (dismissState.targetValue) {
                    SwipeToDismissBoxValue.StartToEnd -> RailColors.green.copy(alpha = 0.18f)
                    SwipeToDismissBoxValue.EndToStart -> RailColors.faint.copy(alpha = 0.18f)
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                },
                label = "swipeReveal",
            )
            Box(
                Modifier.fillMaxSize().background(reveal).padding(horizontal = 24.dp),
                contentAlignment = when (dismissState.targetValue) {
                    SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                    else -> Alignment.CenterEnd
                },
            ) {
                if (dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd) {
                    Icon(Icons.Default.Check, "Success", tint = RailColors.green, modifier = Modifier.size(24.dp))
                } else if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                    Icon(Icons.Default.SkipNext, "Skip", tint = RailColors.dim, modifier = Modifier.size(24.dp))
                }
            }
        },
    ) {
        Box(Modifier.onGloballyPositioned { rowCoordinates = it }.elementScrim()) { RailMainRow(row, serif, sans, mono) }
    }
}

/**
 * Single control bar at the very bottom edge — everything is thumb-reachable per the
 * reachability rule. Undo/redo are the most-used controls, so they sit large on the right
 * where the thumb rests. Persistent chrome keeps fixed leftmost slots so entering a folder
 * never shifts Refresh or Settings; contextual back/home actions appear after them.
 */
@Composable
private fun RailBottomBar(
    uiState: UiState,
    onSync: () -> Unit,
    onSettings: () -> Unit,
    onToggleMode: () -> Unit,
    onBackWorld: (() -> Unit)?,
    onHomeWorld: (() -> Unit)?,
    onQuickAdd: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().elementScrim().padding(horizontal = 10.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onSync, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Refresh, "Sync", tint = RailColors.faint, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onSettings, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Settings, "Settings", tint = RailColors.faint, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onToggleMode, modifier = Modifier.size(48.dp)) {
            Icon(
                if (uiState.mode == ScreenMode.MAIN) Icons.Default.Edit else Icons.AutoMirrored.Filled.List,
                "Switch mode",
                tint = RailColors.text,
                modifier = Modifier.size(20.dp),
            )
        }
        if (onBackWorld != null) {
            IconButton(onClick = onBackWorld, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to parent folder", tint = RailColors.text, modifier = Modifier.size(20.dp))
            }
        }
        if (onHomeWorld != null) {
            IconButton(onClick = onHomeWorld, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Home, "Return to base tree", tint = RailColors.text, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onQuickAdd, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Default.Add, "Quick add task", tint = RailColors.green, modifier = Modifier.size(30.dp))
        }
        IconButton(onClick = onUndo, enabled = uiState.canUndo, modifier = Modifier.size(56.dp)) {
            Icon(Tabler.Outline.ArrowBackUp, "Undo", tint = if (uiState.canUndo) RailColors.text else RailColors.faint, modifier = Modifier.size(28.dp))
        }
        IconButton(onClick = onRedo, enabled = uiState.canRedo, modifier = Modifier.size(56.dp)) {
            Icon(Tabler.Outline.ArrowForwardUp, "Redo", tint = if (uiState.canRedo) RailColors.text else RailColors.faint, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun RailEditorWorldPager(
    uiState: UiState,
    worldStack: List<String>,
    onWorldStackChange: (List<String>) -> Unit,
    onNavigateEditorPath: (String) -> Unit,
    onToggleExpanded: (String) -> Unit,
    onAddChild: (EditorTaskUi) -> Unit,
    onDelete: (String) -> Unit,
    onEdit: (EditorTaskUi) -> Unit,
    onMoveItem: (String, Int) -> Unit,
    serif: FontFamily,
    sans: FontFamily,
    mono: FontFamily,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        var offsetPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        var stagedRootId by remember { mutableStateOf<String?>(null) }
        var settling by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val currentRootId = worldStack.lastOrNull()
        val currentRows = uiState.editorItemsByWorld[currentRootId ?: BASE_EDITOR_WORLD_KEY].orEmpty()
        val stagedRows = stagedRootId?.let { uiState.editorItemsByWorld[it] }.orEmpty()

        fun dragForward(folderId: String, delta: Float) {
            if (settling || delta >= 0f) return
            if (stagedRootId == null) stagedRootId = folderId
            if (stagedRootId == folderId) offsetPx = (offsetPx + delta).coerceIn(-width, 0f)
        }
        fun dragBack(delta: Float) {
            if (settling || worldStack.isEmpty() || delta <= 0f) return
            if (stagedRootId == null) stagedRootId = worldStack.dropLast(1).lastOrNull() ?: BASE_EDITOR_WORLD_KEY
            offsetPx = (offsetPx + delta).coerceIn(0f, width)
        }
        fun finishDrag() {
            val target = stagedRootId ?: return
            val forward = offsetPx < 0f
            // Folder navigation is a short intentional flick, not a full-screen swipe.
            val commit = kotlin.math.abs(offsetPx) >= width * 0.12f
            settling = true
            scope.launch {
                val animation = Animatable(offsetPx)
                animation.animateTo(
                    if (commit) if (forward) -width else width else 0f,
                    animationSpec = tween(if (commit) 220 else 180, easing = FastOutSlowInEasing),
                ) { offsetPx = value }
                if (commit) {
                    onWorldStackChange(
                        if (forward) worldStack + target else worldStack.dropLast(1),
                    )
                }
                offsetPx = 0f
                stagedRootId = null
                settling = false
            }
        }
        fun cancelDrag() {
            if (stagedRootId != null) finishDrag()
        }

        Box(Modifier.fillMaxSize()) {
            if (stagedRootId != null && stagedRows.isNotEmpty()) {
                val stagedRoot = stagedRootId.takeUnless { it == BASE_EDITOR_WORLD_KEY }
                EditorWorldPage(
                    uiState = uiState.copy(editorItems = stagedRows, focusedEditorRootId = stagedRoot),
                    onNavigateEditorPath = onNavigateEditorPath,
                    onToggleExpanded = onToggleExpanded,
                    onAddChild = onAddChild,
                    onDelete = onDelete,
                    onEdit = onEdit,
                    onMoveItem = onMoveItem,
                    onForwardDrag = { _, _ -> },
                    onBackDrag = { },
                    onDragEnd = { },
                    serif = serif,
                    sans = sans,
                    mono = mono,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        translationX = if (offsetPx < 0f) width + offsetPx else -width + offsetPx
                    },
                )
            }
            EditorWorldPage(
                uiState = uiState.copy(editorItems = currentRows, focusedEditorRootId = currentRootId),
                onNavigateEditorPath = onNavigateEditorPath,
                onToggleExpanded = onToggleExpanded,
                onAddChild = onAddChild,
                onDelete = onDelete,
                onEdit = onEdit,
                onMoveItem = onMoveItem,
                onForwardDrag = ::dragForward,
                onBackDrag = ::dragBack,
                onDragEnd = ::finishDrag,
                serif = serif,
                sans = sans,
                mono = mono,
                modifier = Modifier.fillMaxSize().graphicsLayer { translationX = offsetPx },
            )
        }
    }
}

@Composable
private fun EditorWorldPage(
    uiState: UiState,
    onNavigateEditorPath: (String) -> Unit,
    onToggleExpanded: (String) -> Unit,
    onAddChild: (EditorTaskUi) -> Unit,
    onDelete: (String) -> Unit,
    onEdit: (EditorTaskUi) -> Unit,
    onMoveItem: (String, Int) -> Unit,
    onForwardDrag: (String, Float) -> Unit,
    onBackDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    serif: FontFamily,
    sans: FontFamily,
    mono: FontFamily,
    modifier: Modifier,
) = Column(modifier) {
    RailEditorPathInput(
        path = uiState.editorLocationPath,
        error = uiState.editorPathError,
        onSubmit = onNavigateEditorPath,
    )
    RailEditorTree(uiState, onToggleExpanded, onAddChild, onDelete, onEdit, onMoveItem, onForwardDrag, onBackDrag, onDragEnd, serif, sans, mono)
}

internal val RANK_ICONS: Map<Rank, ImageVector> = mapOf(
    Rank.BRONZE to Tabler.Outline.Medal,
    Rank.SILVER to Tabler.Outline.ShieldStar,
    Rank.GOLD to Tabler.Outline.Trophy,
    Rank.PLATINUM to Tabler.Outline.Diamond,
    Rank.DIAMOND to Tabler.Outline.Diamonds,
    Rank.MASTER to Tabler.Outline.Crown,
    Rank.GRAND_MASTER to Tabler.Outline.Sparkles,
)

internal fun rankIcon(rank: Rank): ImageVector = RANK_ICONS[rank] ?: Tabler.Outline.Medal

private fun rankAccent(rank: Rank): Color = when (rank) {
    Rank.BRONZE -> Color(0xFFC47A44)
    Rank.SILVER -> Color(0xFFB7C2D0)
    Rank.GOLD -> Color(0xFFE0A458)
    Rank.PLATINUM -> Color(0xFF66B8E8)
    Rank.DIAMOND -> Color(0xFF9DD7F2)
    Rank.MASTER -> Color(0xFFC49BE8)
    Rank.GRAND_MASTER -> Color(0xFFF0D48A)
}

/**
 * Non-interactive display module: circular progress ring for the current rank.
 * Static information only — no clickable affordances — so it can live in the
 * low-frequency top zone while the task list keeps the bottom, thumb-reachable.
 */
@Composable
private fun RailRankModule(rankProgress: RankProgress, serif: FontFamily, mono: FontFamily, effects: RailEffects?) {
    val rankLabel = rankProgress.rank.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
    val targetProgress = rankProgress.progress.coerceIn(0f, 1f)
    // The ring withholds newly-earned progress until each spark lands, then releases its share,
    // so the sweep ticks up spark-by-spark (like an XP bar) instead of gliding up all at once.
    var settledProgress by remember { androidx.compose.runtime.mutableFloatStateOf(targetProgress) }
    val fraction = effects?.completion?.arrivedFraction ?: 1f
    // A rank-up wrap or a point loss moves the target below where we've settled; never animate
    // backwards through it — snap the baseline to the real value.
    if (targetProgress < settledProgress) settledProgress = targetProgress
    if (fraction >= 1f) settledProgress = targetProgress
    val heldTarget = settledProgress + (targetProgress - settledProgress) * fraction
    // effects == null means performance mode: draw the raw value, no animations at all.
    // A short tween makes each spark's release a visible tick rather than one long glide.
    val animatedSweep by animateFloatAsState(heldTarget, tween(120, easing = FastOutSlowInEasing), label = "rankSweep")
    val sweep = if (effects == null) targetProgress else animatedSweep
    val pulse = remember { Animatable(1f) }
    if (effects != null) {
        val sfx = LocalSoundEffects.current
        // Multiple same-frame arrivals collapse into one tick; the 60ms floor keeps a dense
        // burst from turning into noise. Pitch climbs with the flight's progress, XP-orb style.
        var lastTickAt by remember { mutableStateOf(kotlin.time.TimeSource.Monotonic.markNow()) }
        LaunchedEffect(effects.completion.arrivalTick) {
            if (effects.completion.arrivalTick > 0) {
                if (lastTickAt.elapsedNow().inWholeMilliseconds >= 60) {
                    lastTickAt = kotlin.time.TimeSource.Monotonic.markNow()
                    val pitch = 0.9f + 0.5f * effects.completion.arrivedFraction + kotlin.random.Random.nextFloat() * 0.1f
                    sfx.play(SoundId.SPARK_TICK, gain = 0.5f, pitch = pitch)
                }
                pulse.animateTo(1.012f, tween(90, easing = FastOutSlowInEasing))
                pulse.animateTo(1f, spring(stiffness = Spring.StiffnessLow))
            }
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .elementScrim()
            .padding(top = 64.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(148.dp)
                .graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }
                .onGloballyPositioned { coords -> effects?.ringCenter = coords.boundsInRoot().center },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(148.dp)) {
                val stroke = 10.dp.toPx()
                val diameter = size.minDimension - stroke
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)
                drawArc(
                    color = RailColors.rail,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = railRarityColor(TaskRarity.RARE),
                    startAngle = -90f,
                    sweepAngle = 360f * sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Icon(
                    imageVector = rankIcon(rankProgress.rank),
                    contentDescription = rankLabel,
                    tint = rankAccent(rankProgress.rank),
                    modifier = Modifier.size(36.dp),
                )
                Text(rankLabel, color = RailColors.text, fontFamily = serif, fontSize = 16.sp)
                Text("${(rankProgress.progress * 100).toInt()}%", color = RailColors.faint, fontFamily = mono, fontSize = 11.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RailMainList(
    mainItems: List<MainTaskUi>,
    onMarkSuccess: (TodoItem) -> Unit,
    onMarkSkip: (TodoItem) -> Unit,
    serif: FontFamily,
    sans: FontFamily,
    mono: FontFamily,
) {
    // Reverse so the next-due task renders at the bottom — closest to the thumb.
    // Repository updates are asynchronous, so temporarily remove a completed row
    // after its confirmation. It is restored when the repository emits the same
    // task with its new due time.
    var dismissedDueAts by remember { mutableStateOf<Map<String, Long?>>(emptyMap()) }
    LaunchedEffect(mainItems) {
        dismissedDueAts = dismissedDueAts.filter { (id, dismissedDueAt) ->
            mainItems.any { it.item.id == id && it.item.nextDueAt == dismissedDueAt }
        }
    }
    val stack = mainItems.asReversed().filterNot { it.item.id in dismissedDueAts }
    val sfx = LocalSoundEffects.current
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
        // A reschedule changes the task's display version even though its stable ID
        // remains the same. Including that version recreates SwipeToDismissBox in its
        // settled state when the task comes back with its new due time.
        items(stack, key = { "${it.item.id}:${it.item.nextDueAt}:${it.item.updatedAt}" }) { row ->
            var pendingOutcome by remember(row.item.id) { mutableStateOf<SwipeToDismissBoxValue?>(null) }
            val dismissState = rememberSwipeToDismissBoxState()
            LaunchedEffect(dismissState.currentValue, pendingOutcome) {
                val value = dismissState.currentValue
                if (value == SwipeToDismissBoxValue.Settled || pendingOutcome != null) return@LaunchedEffect
                pendingOutcome = value
                when (value) {
                    SwipeToDismissBoxValue.StartToEnd -> sfx.play(SoundId.COMPLETE_POP)
                    SwipeToDismissBoxValue.EndToStart -> sfx.play(SoundId.SKIP, gain = 0.8f)
                    SwipeToDismissBoxValue.Settled -> Unit
                }
                delay(1_000)
                dismissedDueAts = dismissedDueAts + (row.item.id to row.item.nextDueAt)
                when (value) {
                    SwipeToDismissBoxValue.StartToEnd -> onMarkSuccess(row.item)
                    SwipeToDismissBoxValue.EndToStart -> onMarkSkip(row.item)
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
            SwipeToDismissBox(
                state = dismissState,
                gesturesEnabled = pendingOutcome == null,
                backgroundContent = {
                    val reveal by animateColorAsState(
                        when (dismissState.targetValue) {
                            SwipeToDismissBoxValue.StartToEnd -> RailColors.green.copy(alpha = 0.18f)
                            SwipeToDismissBoxValue.EndToStart -> RailColors.faint.copy(alpha = 0.18f)
                            SwipeToDismissBoxValue.Settled -> androidx.compose.ui.graphics.Color.Transparent
                        },
                        label = "swipeReveal",
                    )
                    Box(
                        Modifier.fillMaxSize().background(reveal).padding(horizontal = 24.dp),
                        contentAlignment = when (dismissState.targetValue) {
                            SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                            else -> Alignment.CenterEnd
                        },
                    ) {
                        when (dismissState.targetValue) {
                            SwipeToDismissBoxValue.StartToEnd -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Check, "Success", tint = RailColors.green, modifier = Modifier.size(24.dp))
                                Text("+${row.basePoints}", color = RailColors.green, fontFamily = mono, fontSize = 15.sp)
                            }
                            SwipeToDismissBoxValue.EndToStart -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("skip", color = RailColors.dim, fontFamily = mono, fontSize = 15.sp)
                                Icon(Icons.Default.SkipNext, "Skip", tint = RailColors.dim, modifier = Modifier.size(24.dp))
                            }
                            SwipeToDismissBoxValue.Settled -> Unit
                        }
                    }
                },
            ) {
                Box(Modifier.elementScrim()) {
                    RailMainRow(row, serif, sans, mono)
                }
            }
        }
    }
}

@Composable
private fun RailMainRow(row: MainTaskUi, serif: FontFamily, sans: FontFamily, mono: FontFamily) {
    val rc = railRarityColor(row.rarityToken)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.mainRowSlot(),
    ) {
        Spacer(Modifier.width(24.dp))
        Box(Modifier.width(64.dp), contentAlignment = Alignment.CenterStart) {
            Box(
                Modifier
                    .size(50.dp)
                    .border(2.dp, rc, CircleShape)
                    .clip(CircleShape)
                    .background(RailColors.node),
                contentAlignment = Alignment.Center,
            ) {
                Text(row.item.icon, color = RailColors.text, fontFamily = railEmojiFamily(), fontSize = 21.sp)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.Start) {
            row.parentTitle?.let { parentTitle ->
                Text(
                    text = listOfNotNull(row.parentIcon?.takeIf(String::isNotBlank), parentTitle).joinToString(" "),
                    color = RailColors.dim,
                    fontFamily = sans,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                row.item.title,
                color = RailColors.text,
                fontFamily = serif,
                fontSize = 22.sp,
                textAlign = TextAlign.Start,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (row.basePoints > 0) {
                    Text("+${row.basePoints}", color = rc, fontFamily = sans, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                if (row.item.effectiveVanished) {
                    Icon(Tabler.Outline.Ghost, "Vanishes after resolving", tint = RailColors.warning, modifier = Modifier.size(14.dp))
                }
                Text(row.countdown, color = railDeadlineColor(row.deadlineUrgency), fontFamily = mono, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(16.dp))
    }
}

internal enum class ConnectorSegmentShape {
    TopToCenter,
    CenterToBottom,
    Full,
}

internal data class ConnectorSegment(
    // The structural trunk piece for this row+lane, always drawn dim.
    val shape: ConnectorSegmentShape,
    val parentRarityToken: String,
    // The portion of this row+lane that lies on an active path, drawn bright on top of the
    // structural piece. Null when this row+lane is not on any active path. It starts at the
    // current leaf's own center (CenterToBottom) so the highlight never overshoots upward past
    // the branch point into inactive siblings that share the same structural trunk.
    val activeShape: ConnectorSegmentShape? = null,
)

/**
 * Deterministic, index-only tree geometry — no pixel measurement. Each lane's trunk is
 * shared by every child of the same parent, running from the topmost child's row down to
 * the parent's own row.
 */
internal fun parentIndexForConnector(rows: List<EditorTaskUi>, childIndex: Int): Int? {
    val child = rows.getOrNull(childIndex) ?: return null
    if (child.depth == 0) return null
    return (childIndex + 1 until rows.size).firstOrNull { rows[it].depth == child.depth - 1 }
}

/**
 * The set of child ids whose edge to its parent lies on a currently-resolved representative
 * path. Computed per path (each task-folder's own path, plus the day root's global path) so
 * that a child→parent edge is active only when that exact edge is on some path — never as a
 * side effect of two unrelated paths sharing a node set. A parent has at most one active child,
 * since a representative path passes through exactly one child of each node it touches.
 */
internal fun activeEdgeChildIds(rows: List<EditorTaskUi>, dayRootPathIds: Set<String>): Set<String> {
    val parentById = rows.associate { it.item.id to it.item.parentId }
    val paths = rows.filter { it.item.kind != NodeKind.FOLDER && it.canExpand }.map { it.activePathIds } +
        listOf(dayRootPathIds)
    val result = mutableSetOf<String>()
    paths.forEach { path ->
        path.forEach { id ->
            val parent = parentById[id]
            if (parent != null && parent in path) result += id
        }
    }
    return result
}

internal fun buildConnectorMap(
    rows: List<EditorTaskUi>,
    activeEdgeChildIds: Set<String>,
): Map<Int, Map<Int, ConnectorSegment>> {
    data class Key(val laneDepth: Int, val parentIndex: Int)

    val childrenByKey = mutableMapOf<Key, MutableList<Int>>()
    rows.forEachIndexed { index, row ->
        if (row.depth > 0) {
            val parentIndex = parentIndexForConnector(rows, index) ?: return@forEachIndexed
            childrenByKey.getOrPut(Key(row.depth - 1, parentIndex)) { mutableListOf() }.add(index)
        }
    }

    val byRow = mutableMapOf<Int, MutableMap<Int, ConnectorSegment>>()
    childrenByKey.forEach { (key, children) ->
        val start = children.min()
        // At most one child of this parent is on an active path; the highlight is a single
        // unbroken span from that child's own center down to the parent — including the
        // pass-through rows of inactive siblings that fall between them. Crucially it begins at
        // the active child (CenterToBottom), NOT at the lane's topmost child, so it never bleeds
        // upward past the branch point.
        val activeChildIndex = children.firstOrNull { rows[it].item.id in activeEdgeChildIds }
        for (rowIndex in start..key.parentIndex) {
            val shape = when (rowIndex) {
                start -> ConnectorSegmentShape.CenterToBottom
                key.parentIndex -> ConnectorSegmentShape.TopToCenter
                else -> ConnectorSegmentShape.Full
            }
            val activeShape = if (activeChildIndex != null && rowIndex in activeChildIndex..key.parentIndex) {
                when (rowIndex) {
                    activeChildIndex -> ConnectorSegmentShape.CenterToBottom
                    key.parentIndex -> ConnectorSegmentShape.TopToCenter
                    else -> ConnectorSegmentShape.Full
                }
            } else {
                null
            }
            byRow.getOrPut(rowIndex) { mutableMapOf() }[key.laneDepth] = ConnectorSegment(
                shape = shape,
                parentRarityToken = rows[key.parentIndex].rarityToken,
                activeShape = activeShape,
            )
        }
    }
    return byRow
}

@Composable
private fun RailEditorTree(
    uiState: UiState,
    onToggleExpanded: (String) -> Unit,
    onAddChild: (EditorTaskUi) -> Unit,
    onDelete: (String) -> Unit,
    onEdit: (EditorTaskUi) -> Unit,
    onMoveItem: (String, Int) -> Unit,
    onForwardDrag: (String, Float) -> Unit,
    onBackDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    serif: FontFamily,
    sans: FontFamily,
    mono: FontFamily,
) {
    val tokens = RailEditorTokens
    val laneStep = tokens.laneStep
    val baseLaneOffset = tokens.baseLaneOffset
    val perfMode = uiState.settings.performanceMode
    // Performance mode: connector geometry is never computed, not merely hidden.
    val activeEdges = if (perfMode) emptySet() else remember(uiState.editorItems, uiState.currentTaskPathIds) {
        activeEdgeChildIds(uiState.editorItems, uiState.currentTaskPathIds)
    }
    val connectorMap = if (perfMode) emptyMap() else remember(uiState.editorItems, activeEdges) {
        buildConnectorMap(uiState.editorItems, activeEdges)
    }
    // Scope the whole list to the world it renders. Without this, switching worlds reuses the
    // same LazyColumn and animateItem cross-fades the OLD tree's rows against the new world's
    // for a split second — the disorienting "whole original tree flashes" bug. A fresh list
    // per world swaps instantly; expand/collapse within a world still animates.
    key(uiState.focusedEditorRootId) {
    // Born already scrolled to the bottom anchor: scrolling there after the first frame flashes
    // the top of the tree for a frame when returning to a world taller than the viewport.
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = uiState.editorItems.lastIndex.coerceAtLeast(0),
    )
    // Re-anchor only when the list first fills (app startup inside this world) — NOT on every
    // size change, otherwise expanding/collapsing a folder yanks the view to the bottom.
    LaunchedEffect(uiState.editorItems.isNotEmpty()) {
        if (uiState.editorItems.isNotEmpty()) listState.scrollToItem(uiState.editorItems.lastIndex)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(bottom = tokens.listBottomPadding).pointerInput(uiState.focusedEditorRootId) {
            detectHorizontalDragGestures(
                onHorizontalDrag = { _, delta ->
                    if (delta > 0f && uiState.focusedEditorRootId != null) onBackDrag(delta)
                },
                onDragEnd = onDragEnd,
                onDragCancel = onDragEnd,
            )
        },
        verticalArrangement = Arrangement.Bottom,
    ) {
        itemsIndexed(uiState.editorItems, key = { _, row -> row.item.id }) { index, row ->
            val rc = railRarityColor(row.rarityToken)
            // Folder color still conveys its inherited rarity; only the written rarity label
            // is hidden from folder rows.
            val nodeColor = rc
            val laneOffset = baseLaneOffset + (row.depth * laneStep.value).dp
            // Size each row's gutter only for its own nesting depth. A global max-depth
            // gutter makes expanding one branch push every title in the tree to the right.
            val laneAreaWidth = tokens.baseLaneAreaWidth + (row.depth * laneStep.value).dp
            val iconSize = if (!row.isLeafTask) tokens.folderNodeSize else tokens.leafNodeSize
            val iconFontSize = if (!row.isLeafTask) tokens.folderNodeIconSize else tokens.leafNodeIconSize
            val toggleModifier = if (row.canExpand) {
                Modifier.clickable { onToggleExpanded(row.item.id) }
            } else {
                Modifier
            }
            val isFocusedRoot = uiState.focusedEditorRootId == row.item.id
            val rowSegments = connectorMap[index].orEmpty()
            val elbowActive = row.item.id in activeEdges
            val connectorModifier = if (perfMode) Modifier else Modifier.drawBehind {
                // Inactive structural lines sit quietly in the background; the active path to the
                // current task is drawn brighter and thicker so it clearly stands out.
                val idleStroke = tokens.connectorIdleStroke.toPx()
                val activeStroke = tokens.connectorActiveStroke.toPx()
                fun lineColor(token: String, active: Boolean): Color {
                    val base = railRarityColor(token)
                    return if (active) lerp(base, Color.White, 0.28f) else base.copy(alpha = 0.22f)
                }
                // Rows are separated by vertical padding; extend trunk segments past the
                // row bounds so adjacent rows' segments meet and read as one line.
                val bleed = tokens.connectorBleed.toPx()
                val centerY = size.height / 2f
                fun laneX(depth: Int): Float = (baseLaneOffset + (depth * laneStep.value).dp).toPx()
                fun drawSegment(shape: ConnectorSegmentShape, x: Float, color: Color, width: Float) {
                    when (shape) {
                        ConnectorSegmentShape.Full -> drawLine(color, Offset(x, -bleed), Offset(x, size.height + bleed), width)
                        ConnectorSegmentShape.CenterToBottom -> drawLine(color, Offset(x, centerY), Offset(x, size.height + bleed), width)
                        ConnectorSegmentShape.TopToCenter -> drawLine(color, Offset(x, -bleed), Offset(x, centerY), width)
                    }
                }
                rowSegments.forEach { (laneDepth, segment) ->
                    val x = laneX(laneDepth)
                    // Dim structural trunk first, then the bright active portion layered on top —
                    // the active portion starts at the current leaf's center, so it never
                    // overshoots upward past the branch point into inactive siblings.
                    drawSegment(segment.shape, x, lineColor(segment.parentRarityToken, active = false), idleStroke)
                    segment.activeShape?.let {
                        drawSegment(it, x, lineColor(segment.parentRarityToken, active = true), activeStroke)
                    }
                }
                parentIndexForConnector(uiState.editorItems, index)?.let { parentIndex ->
                    val color = lineColor(uiState.editorItems[parentIndex].rarityToken, elbowActive)
                    val width = if (elbowActive) activeStroke else idleStroke
                    drawLine(color, Offset(laneX(row.depth), centerY), Offset(laneX(row.depth - 1), centerY), width)
                }
            }
            // Expanding a folder inserts/removes rows in the data; animateItem fades new rows
            // in and slides surviving rows to their new slots instead of jumping.
            val itemModifier = if (perfMode) Modifier else Modifier.animateItem(
                fadeInSpec = tween(180, easing = LinearOutSlowInEasing),
                placementSpec = tween(220, easing = FastOutSlowInEasing),
                fadeOutSpec = tween(120),
            )
            val completedAlphaTarget = if (row.isCompleted) 0.55f else 1f
            val completedAlpha = if (perfMode) completedAlphaTarget else animateFloatAsState(completedAlphaTarget, tween(250), label = "rowDim").value
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = itemModifier.fillMaxWidth().elementScrim().alpha(completedAlpha).padding(vertical = tokens.rowVerticalPadding),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().weight(1f).then(toggleModifier).pointerInput(row.item.id, isFocusedRoot) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, delta ->
                                if (delta > 0f && uiState.focusedEditorRootId != null) {
                                    onBackDrag(delta)
                                } else if (delta < 0f && row.canExpand && !isFocusedRoot) {
                                    onForwardDrag(row.item.id, delta)
                                }
                            },
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragEnd,
                        )
                    },
                ) {
                    Box(Modifier.width(laneAreaWidth).then(connectorModifier)) {
                    Box(
                        Modifier
                            .offset(x = laneOffset - tokens.nodeOffsetFromLane)
                            .size(tokens.nodeHitAreaSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(iconSize)
                            .border(tokens.nodeBorderWidth, nodeColor, CircleShape)
                                .clip(CircleShape)
                                .background(RailColors.node),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (row.isCompleted) Icon(Icons.Default.Check, "Completed", tint = RailColors.green, modifier = Modifier.size(tokens.completedNodeIconSize))
                            else Text(row.item.icon, color = RailColors.text, fontFamily = railEmojiFamily(), fontSize = iconFontSize)
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = tokens.rowContentHorizontalPadding, vertical = tokens.rowContentVerticalPadding),
                    verticalArrangement = Arrangement.spacedBy(tokens.rowContentGap),
                    horizontalAlignment = Alignment.Start,
                ) {
                    val nodeTypeIcon = when {
                        row.item.kind == NodeKind.ROTATING_FOLDER -> Tabler.Outline.Repeat
                        row.item.kind == NodeKind.FOLDER -> Tabler.Outline.Folder
                        row.item.kind == NodeKind.TASK_FOLDER -> Tabler.Outline.Hierarchy
                        else -> Tabler.Outline.Check
                    }
                    val nodeTypeColor = when {
                        row.item.kind == NodeKind.ROTATING_FOLDER -> RailColors.warning
                        row.item.kind == NodeKind.FOLDER -> rc
                        row.item.kind == NodeKind.TASK_FOLDER -> rc
                        else -> RailColors.dim
                    }
                    val nodeTypeDescription = when (row.item.kind) {
                        NodeKind.ROTATING_FOLDER -> "Rotating folder"
                        NodeKind.FOLDER -> "Folder"
                        NodeKind.TASK_FOLDER -> "Task folder"
                        NodeKind.TASK -> "Task"
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(tokens.titleAccessoryGap), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            row.item.title,
                            color = if (row.rotationSlotIndex != null && !row.isCurrentRotationSlot) RailColors.dim else RailColors.text,
                            fontFamily = serif,
                            fontSize = if (!row.isLeafTask) tokens.titleSize else tokens.leafTitleSize,
                            fontWeight = if (!row.isLeafTask) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.Start,
                        )
                        Icon(
                            nodeTypeIcon,
                            contentDescription = nodeTypeDescription,
                            tint = nodeTypeColor,
                            modifier = Modifier.size(tokens.nodeTypeIconSize).semantics { contentDescription = "Node type $nodeTypeDescription" },
                        )
                        if (row.item.effectiveVanished) {
                            Icon(Tabler.Outline.Ghost, "Vanishes after resolving", tint = RailColors.warning, modifier = Modifier.size(tokens.nodeTypeIconSize))
                        }
                        row.rotationSlotIndex?.let { slot ->
                            Text(
                                "$slot",
                                color = if (row.isCurrentRotationSlot) rc else RailColors.faint,
                                fontFamily = mono,
                                fontSize = tokens.metadataSize,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.semantics {
                                    contentDescription = if (row.isCurrentRotationSlot) "Current rotation slot $slot" else "Rotation slot $slot"
                                },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(tokens.metadataGap), verticalAlignment = Alignment.CenterVertically) {
                        if (row.basePoints > 0) Text("+${row.basePoints}", color = rc, fontFamily = sans, fontSize = tokens.metadataSize, fontWeight = FontWeight.SemiBold)
                        val displayTime = if (row.item.kind == NodeKind.ROTATING_FOLDER) {
                            row.currentDescendantScheduledTimeMinutes ?: row.item.effectiveScheduledTimeMinutes
                        } else row.item.effectiveScheduledTimeMinutes
                        Text(RecurringTaskScheduler.formatEditorTime(displayTime), color = RailColors.faint, fontFamily = mono, fontSize = tokens.metadataSize)
                        // The day root is the task-folder for everything: it always shows the
                        // single most-urgent task across the whole tree, same as any other
                        // collapsed task-folder, sourced from the global resolution instead of
                        // a per-branch one since the root itself is a plain FOLDER node.
                        val descendantTitle = if (row.item.isDayRoot) uiState.currentTaskTitle else row.currentDescendantTitle
                        if ((!row.item.isExpanded || row.item.kind == NodeKind.ROTATING_FOLDER) && descendantTitle != null) {
                            Text(
                                "· $descendantTitle",
                                color = railRarityColor(row.currentDescendantRarityToken ?: row.rarityToken),
                                fontFamily = mono,
                                fontSize = tokens.annotationSize,
                            )
                        }
                        if (row.showEmptyTaskFolderWarning) {
                            Text(
                                if (row.item.kind == NodeKind.ROTATING_FOLDER) "⚠ selected slot has no task" else "⚠ add tasks or remove folder",
                                color = RailColors.warning,
                                fontFamily = mono,
                                fontSize = tokens.warningSize,
                            )
                        }
                        if (row.canExpand) {
                            if (perfMode) {
                                Icon(
                                    if (row.item.isExpanded) Icons.Default.KeyboardArrowUp else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    if (row.item.isExpanded) "Collapse folder" else "Expand folder",
                                    tint = RailColors.dim,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                val chevronRotation by animateFloatAsState(if (row.item.isExpanded) -90f else 0f, tween(180), label = "chevron")
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    if (row.item.isExpanded) "Collapse folder" else "Expand folder",
                                    tint = RailColors.dim,
                                    modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = chevronRotation },
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.width(if (row.rotationSlotIndex != null) tokens.rotationActionAreaWidth else tokens.standardActionAreaWidth),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (row.rotationSlotIndex != null) {
                        IconButton(
                            onClick = { onMoveItem(row.item.id, -1) },
                            enabled = row.canMoveUp,
                            modifier = Modifier.size(tokens.actionButtonSize),
                        ) { Icon(Icons.Default.KeyboardArrowUp, "Move rotation slot ${row.item.title} up", tint = RailColors.dim) }
                        IconButton(
                            onClick = { onMoveItem(row.item.id, 1) },
                            enabled = row.canMoveDown,
                            modifier = Modifier.size(tokens.actionButtonSize),
                        ) { Icon(Icons.Default.KeyboardArrowDown, "Move rotation slot ${row.item.title} down", tint = RailColors.dim) }
                    }
                    if (row.item.kind != NodeKind.TASK) {
                        IconButton(onClick = { onAddChild(row) }, modifier = Modifier.size(tokens.actionButtonSize)) {
                            Icon(Icons.Default.Add, "Add child", tint = RailColors.dim, modifier = Modifier.size(tokens.actionIconSize))
                        }
                    } else {
                        IconButton(onClick = { onDelete(row.item.id) }, modifier = Modifier.size(tokens.actionButtonSize)) {
                            Icon(Icons.Default.Delete, "Delete task", tint = RailColors.danger, modifier = Modifier.size(tokens.actionIconSize))
                        }
                    }
                    IconButton(onClick = { onEdit(row) }, modifier = Modifier.size(tokens.actionButtonSize)) {
                        Icon(Icons.Default.Edit, "Edit item", tint = RailColors.dim, modifier = Modifier.size(tokens.actionIconSize))
                    }
                }
            }
        }
    }
    }
}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RailLocationAutocomplete(
    locations: List<TaskLocationUi>,
    movingItem: TodoItem?,
    selectedId: String,
    onSelect: (String) -> Unit,
    onResolvedChange: (Boolean) -> Unit,
    mono: FontFamily,
) {
    val byId = locations.associateBy { it.id }
    val selectedPath = byId[selectedId]?.path.orEmpty()
    var query by remember(movingItem?.id, selectedId) { mutableStateOf(selectedPath) }
    var showSuggestions by remember(movingItem?.id) { mutableStateOf(false) }
    fun isInsideMovingSubtree(location: TaskLocationUi): Boolean {
        val movingId = movingItem?.id ?: return false
        var cursor: TaskLocationUi? = location
        val visited = mutableSetOf<String>()
        while (cursor != null && visited.add(cursor.id)) {
            if (cursor.id == movingId) return true
            cursor = cursor.parentId?.let(byId::get)
        }
        return false
    }
    val normalizedQuery = query.trim().trim('/')
    val tokens = normalizedQuery.split(Regex("[\\s/]+")).filter(String::isNotBlank)
    val candidates = locations.asSequence()
        .filterNot(::isInsideMovingSubtree)
        .filter { tokens.isEmpty() || tokens.all { token -> it.path.contains(token, ignoreCase = true) } }
        .sortedWith(
            compareByDescending<TaskLocationUi> { it.path.equals(normalizedQuery, ignoreCase = true) }
                .thenByDescending { it.path.substringAfterLast('/').startsWith(tokens.lastOrNull().orEmpty(), ignoreCase = true) }
                .thenByDescending { it.id == selectedId }
                .thenBy { it.path },
        )
        .take(6)
        .toList()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { value ->
                query = value
                showSuggestions = true
                val exact = locations.firstOrNull { it.path.equals(value.trim().trim('/'), ignoreCase = true) && !isInsideMovingSubtree(it) }
                onResolvedChange(exact != null)
                exact?.let { onSelect(it.id) }
            },
            label = { Text("Location — type to search") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewOnFocus()
                .onFocusChanged { if (it.isFocused) showSuggestions = true },
            colors = railFieldColors(),
            trailingIcon = { Icon(Icons.Default.ExpandMore, "Location suggestions", tint = RailColors.dim) },
            supportingText = if (!showSuggestions || query == selectedPath) null else ({ Text("Select a suggested location") }),
        )
        if (showSuggestions) candidates.forEach { location ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { query = location.path; showSuggestions = false; onResolvedChange(true); onSelect(location.id) }
                    .background(if (location.id == selectedId) RailColors.rail.copy(alpha = 0.45f) else RailColors.field)
                    .sizeIn(minHeight = 48.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(location.icon, fontFamily = railEmojiFamily(), fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Text(location.path, color = RailColors.text, fontFamily = mono, fontSize = 12.sp, modifier = Modifier.weight(1f))
                if (location.id == selectedId) Icon(Icons.Default.Check, "Selected location", tint = RailColors.green)
            }
        }
        if (showSuggestions && candidates.isEmpty()) Text("No matching folders", color = RailColors.faint, fontFamily = mono, fontSize = 12.sp)
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun RailEditSheet(
    state: EditorDialogState,
    locations: List<TaskLocationUi>,
    taskNames: List<TaskNameUi>,
    timeInputMode: TimeInputMode,
    openTimePicker: ((currentMinutes: Int, onSelected: (Int) -> Unit) -> Unit)?,
    onDismiss: () -> Unit,
    onDelete: (TodoItem?) -> Unit,
    onMarkSuccess: (TodoItem) -> Unit,
    onMarkSkip: (TodoItem) -> Unit,
    onConfirm: (String?, TodoItem?, String, String, NodeKind, Int?, TaskRarity?, Boolean?, Int?, List<Int>?, String?, Boolean) -> Unit,
    sans: FontFamily,
    mono: FontFamily,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(state) { mutableStateOf(state.title) }
    var parentId by remember(state) { mutableStateOf(state.parentId ?: DAY_ROOT_ID) }
    var locationResolved by remember(state) { mutableStateOf(true) }
    var icon by remember(state) { mutableStateOf(state.icon) }
    var kind by remember(state) { mutableStateOf(state.kind) }
    var hasTime by remember(state) { mutableStateOf(state.item?.id == DAY_ROOT_ID || state.explicitMinutes != null) }
    var hour by remember(state) { mutableIntStateOf((state.explicitMinutes ?: state.effectiveMinutes).div(60)) }
    var minute by remember(state) { mutableIntStateOf((state.explicitMinutes ?: state.effectiveMinutes).rem(60)) }
    var explicitMinutes by remember(state) { mutableStateOf(state.explicitMinutes) }
    var explicitDay by remember(state) { mutableStateOf(state.explicitDay) }
    var rarity by remember(state) { mutableStateOf(state.explicitRarity) }
    var vanished by remember(state) { mutableStateOf(state.explicitVanished) }
    var explicitReminders by remember(state) { mutableStateOf(state.explicitReminderOffsetsMinutes) }
    var reminderInput by remember(state) { mutableStateOf("") }
    var rotationChildId by remember(state) { mutableStateOf(state.selectedRotationChildId) }
    var confirmDestructiveConversion by remember(state) { mutableStateOf(false) }
    val isRoot = state.item?.isFixedRoot == true
    val inheritedLocation = locations.firstOrNull { it.id == parentId }
    val inheritedMinutes = inheritedLocation?.effectiveScheduledTimeMinutes ?: state.effectiveMinutes
    val inheritedRarity = inheritedLocation?.effectiveRarity ?: state.effectiveRarity
    val inheritedVanished = inheritedLocation?.effectiveVanished ?: state.effectiveVanished
    val inheritedReminders = inheritedLocation?.effectiveReminderOffsetsMinutes ?: state.effectiveReminderOffsetsMinutes
    val deadlineIsInherited = when (timeInputMode) {
        TimeInputMode.NATIVE_PICKER -> explicitMinutes == null
        TimeInputMode.MANUAL_AM_PM -> !hasTime
    }
    val duplicateTitle = taskNames.any {
        it.parentId == parentId && it.id != state.item?.id && TaskTree.normalizedTitle(it.title) == TaskTree.normalizedTitle(title)
    }
    val titleError = if (isRoot) null else TaskTree.titleValidationError(title) ?: if (duplicateTitle) "That location already has an item with this name" else null
    val submit: (Boolean) -> Unit = { deleteChildren ->
        onConfirm(
            parentId,
            state.item,
            if (isRoot) state.item.title else title,
            icon,
            kind,
            when (timeInputMode) {
                TimeInputMode.NATIVE_PICKER -> explicitMinutes
                TimeInputMode.MANUAL_AM_PM -> if (hasTime) (hour * 60 + minute) else null
            },
            rarity,
            vanished,
            if (locations.firstOrNull { it.id == parentId }?.path?.startsWith("daily") != false) null else explicitDay,
            explicitReminders,
            rotationChildId,
            deleteChildren,
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = RailColors.sheet) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(if (state.item == null) "Add" else "Edit", color = RailColors.text, fontFamily = sans, fontSize = 18.sp, fontWeight = FontWeight.Bold)

            if (!isRoot) {
                RailLocationAutocomplete(
                    locations = locations,
                    movingItem = state.item,
                    selectedId = parentId,
                    onSelect = { id ->
                        parentId = id
                        if (!hasTime) locations.firstOrNull { it.id == id }?.effectiveScheduledTimeMinutes?.let { minutes ->
                            hour = minutes / 60
                            minute = minutes % 60
                        }
                    },
                    onResolvedChange = { locationResolved = it },
                    mono = mono,
                )
            }

            // Icon is mandatory — any short string, not only emoji.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = icon,
                    onValueChange = { icon = it.take(4) },
                    label = { Text("Icon") },
                    modifier = Modifier.width(96.dp).bringIntoViewOnFocus(),
                    singleLine = true,
                    isError = icon.isBlank(),
                    colors = railFieldColors(),
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Name") },
                    modifier = Modifier.weight(1f).bringIntoViewOnFocus(),
                    singleLine = true,
                    enabled = !isRoot,
                    isError = titleError != null,
                    supportingText = titleError?.let { message -> ({ Text(message) }) },
                    colors = railFieldColors(),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = kind == NodeKind.TASK, onClick = { if (!isRoot) kind = NodeKind.TASK }, label = { Text("Task") }, enabled = !isRoot, colors = railChipColors())
                FilterChip(selected = kind == NodeKind.TASK_FOLDER, onClick = { if (!isRoot) kind = NodeKind.TASK_FOLDER }, label = { Text("Task Folder") }, enabled = !isRoot, colors = railChipColors())
                FilterChip(selected = kind == NodeKind.FOLDER, onClick = { if (!isRoot) kind = NodeKind.FOLDER }, label = { Text("Folder") }, enabled = !isRoot, colors = railChipColors())
                FilterChip(selected = kind == NodeKind.ROTATING_FOLDER, onClick = { if (!isRoot) kind = NodeKind.ROTATING_FOLDER }, label = { Text("Rotating") }, enabled = !isRoot, colors = railChipColors())
            }
            Text(
                when (kind) {
                    NodeKind.TASK -> "Earns or loses points"
                    NodeKind.TASK_FOLDER -> "Groups scored tasks"
                    NodeKind.FOLDER -> "Organize only"
                    NodeKind.ROTATING_FOLDER -> "One child active at a time"
                },
                color = RailColors.dim,
                fontFamily = sans,
                fontSize = 11.sp,
            )
            val selectedCadence = when {
                locations.firstOrNull { it.id == parentId }?.path?.startsWith("monthly") == true -> RootCadence.MONTHLY
                locations.firstOrNull { it.id == parentId }?.path?.startsWith("weekly") == true -> RootCadence.WEEKLY
                else -> RootCadence.DAILY
            }
            if (selectedCadence != RootCadence.DAILY) {
                RailTimeField(
                    label = if (selectedCadence == RootCadence.WEEKLY) "Weekday (1=Mon)" else "Day of month",
                    value = explicitDay ?: 1,
                    min = 1,
                    max = if (selectedCadence == RootCadence.WEEKLY) 7 else 31,
                    onValueChange = { explicitDay = it },
                    modifier = Modifier.width(180.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("After outcome", color = RailColors.dim, fontFamily = sans, fontSize = 13.sp)
                if (vanished == null && !isRoot) InheritedLabel(sans)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val effectiveVanished = vanished ?: inheritedVanished
                FilterChip(selected = !effectiveVanished, onClick = { vanished = if (vanished == false && !isRoot) null else false }, label = { Text("Repeat") }, colors = inheritedChipColors(vanished == null && !isRoot))
                FilterChip(selected = effectiveVanished, onClick = { vanished = if (vanished == true && !isRoot) null else true }, label = { Text("Vanished") }, colors = inheritedChipColors(vanished == null && !isRoot))
            }
            Text(if ((vanished ?: inheritedVanished)) "Disappears after outcome" else "Repeats after outcome", color = RailColors.dim, fontFamily = sans, fontSize = 11.sp)
            if (kind == NodeKind.ROTATING_FOLDER && state.item != null) {
                Text("Current rotation", color = RailColors.dim, fontFamily = sans, fontSize = 13.sp)
                if (state.rotationChildren.isEmpty()) {
                    Text("⚠ Add a child before choosing the current task", color = RailColors.warning, fontFamily = mono, fontSize = 11.sp)
                } else {
                    state.rotationChildren.chunked(3).forEach { children ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            children.forEach { child ->
                                FilterChip(
                                    selected = rotationChildId == child.id,
                                    onClick = { rotationChildId = child.id },
                                    label = { Text(child.title) },
                                    colors = railChipColors(),
                                )
                            }
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Deadline", color = RailColors.dim, fontFamily = sans, fontSize = 13.sp)
                if (deadlineIsInherited && !isRoot) InheritedLabel(sans)
            }
            when (timeInputMode) {
                TimeInputMode.NATIVE_PICKER -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val initial = explicitMinutes ?: inheritedMinutes
                                openTimePicker?.invoke(initial) {
                                    explicitMinutes = it
                                    hasTime = true
                                }
                            },
                        ) {
                            Text((explicitMinutes ?: inheritedMinutes).let(RecurringTaskScheduler::formatEditorTime), color = if (deadlineIsInherited && !isRoot) RailColors.warning else RailColors.text)
                        }
                    }
                    if (!isRoot && explicitMinutes != null) {
                        TextButton(onClick = { explicitMinutes = null; hasTime = false }) { Text("Inherit", color = RailColors.dim) }
                    }
                }
                TimeInputMode.MANUAL_AM_PM -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { hasTime = true }) {
                            Text(if (hasTime) RecurringTaskScheduler.formatEditorTime(hour * 60 + minute) else RecurringTaskScheduler.formatEditorTime(inheritedMinutes), color = if (!hasTime && !isRoot) RailColors.warning else RailColors.text, fontFamily = mono)
                        }
                        if (!isRoot && hasTime) {
                            TextButton(onClick = { hasTime = false }) { Text("Clear", color = RailColors.dim) }
                        }
                    }
                    if (hasTime) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RailTimeField("Hour", displayHour(hour), 1, 12, { value -> hour = to24Hour(value, isPm(hour)) }, Modifier.width(120.dp))
                            RailTimeField("Minute", minute, 0, 59, { minute = it }, Modifier.width(120.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !isPm(hour), onClick = { hour = to24Hour(displayHour(hour), false) }, label = { Text("AM") }, colors = railChipColors())
                            FilterChip(selected = isPm(hour), onClick = { hour = to24Hour(displayHour(hour), true) }, label = { Text("PM") }, colors = railChipColors())
                        }
                    }
                }
            }
            Text("Miss it: points lost", color = RailColors.dim, fontFamily = sans, fontSize = 11.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Reminders", color = RailColors.dim, fontFamily = sans, fontSize = 13.sp)
                if (explicitReminders == null && !isRoot) InheritedLabel(sans)
            }
            val shownReminders = explicitReminders ?: inheritedReminders
            if (shownReminders.isEmpty()) {
                Text("None", color = RailColors.faint, fontFamily = mono, fontSize = 12.sp)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    shownReminders.forEach { offset ->
                        FilterChip(
                            selected = true,
                            onClick = {
                                val base = explicitReminders ?: inheritedReminders
                                explicitReminders = base - offset
                            },
                            label = { Text(TaskReminders.format(offset)) },
                            colors = inheritedChipColors(explicitReminders == null && !isRoot),
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = reminderInput,
                    onValueChange = { reminderInput = it },
                    label = { Text("Add: 10m") },
                    singleLine = true,
                    modifier = Modifier.width(140.dp).bringIntoViewOnFocus(),
                    colors = railFieldColors(),
                )
                OutlinedButton(onClick = {
                    TaskReminders.parse(reminderInput)?.let { offset ->
                        explicitReminders = TaskReminders.normalize((explicitReminders ?: inheritedReminders) + offset)
                        reminderInput = ""
                    }
                }, enabled = TaskReminders.parse(reminderInput) != null) { Text("Add") }
                if (!isRoot && explicitReminders != null) {
                    TextButton(onClick = { explicitReminders = null }) { Text("Inherit", color = RailColors.dim) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Rarity", color = RailColors.dim, fontFamily = sans, fontSize = 13.sp)
                if (rarity == null && !isRoot) InheritedLabel(sans)
            }
            TaskRarity.entries.chunked(3).forEach { rarityRow ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rarityRow.forEach { option ->
                        FilterChip(
                            selected = (rarity ?: inheritedRarity) == option,
                            onClick = { rarity = if (rarity == option && !isRoot) null else option },
                            label = { Text(RankingSystem.rarityLabel(option)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = railRarityColor(option).copy(alpha = if (rarity == null && !isRoot) 0.12f else 0.25f),
                                selectedLabelColor = if (rarity == null && !isRoot) RailColors.warning else railRarityColor(option),
                                labelColor = RailColors.dim,
                                containerColor = RailColors.field,
                            ),
                        )
                    }
                }
            }
            Text(if ((rarity ?: inheritedRarity) == TaskRarity.COMMON) "Reminder — no points" else "More rare = more points", color = RailColors.dim, fontFamily = sans, fontSize = 11.sp)
            if (state.item?.kind == NodeKind.TASK) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { onMarkSuccess(state.item) }) { Text("Complete", color = RailColors.green) }
                    TextButton(onClick = { onMarkSkip(state.item) }) { Text("Skip", color = RailColors.warning) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                if (!isRoot) {
                    TextButton(onClick = { onDelete(state.item) }, enabled = state.item != null) { Text("Delete", color = RailColors.danger) }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Cancel", color = RailColors.dim) }
                Button(
                    onClick = {
                        if (state.item != null && state.hasChildren && kind == NodeKind.TASK) confirmDestructiveConversion = true
                        else submit(false)
                    },
                    enabled = (titleError == null || isRoot) && (locationResolved || isRoot) && icon.isNotBlank() && when (timeInputMode) {
                        TimeInputMode.NATIVE_PICKER -> explicitMinutes != null || !isRoot
                        TimeInputMode.MANUAL_AM_PM -> hasTime || !isRoot
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RailColors.green, contentColor = RailColors.bg),
                ) { Text(if (state.item == null) "Add" else "Save") }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    if (confirmDestructiveConversion) {
        AlertDialog(
            onDismissRequest = { confirmDestructiveConversion = false },
            title = { Text("Delete child tasks?") },
            text = { Text("Converting this container to a task deletes every child task permanently.") },
            confirmButton = { TextButton(onClick = { submit(true); confirmDestructiveConversion = false }) { Text("Delete children", color = RailColors.danger) } },
            dismissButton = { TextButton(onClick = { confirmDestructiveConversion = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun RailTimeField(label: String, value: Int, min: Int, max: Int, onValueChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    var text by remember(label) { mutableStateOf(value.toString().padStart(2, '0')) }
    var isFocused by remember(label) { mutableStateOf(false) }
    LaunchedEffect(value, isFocused) {
        if (!isFocused) text = value.toString().padStart(2, '0')
    }
    val parsed = text.toIntOrNull()
    val isValid = parsed != null && parsed in min..max
    fun commit() {
        if (isValid) onValueChange(parsed)
        else text = value.toString().padStart(2, '0')
    }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            // Keep partial input local so users can erase and replace a value naturally.
            text = raw.filter(Char::isDigit).take(2)
            text.toIntOrNull()?.takeIf { it in min..max }?.let(onValueChange)
        },
        label = { Text(label) },
        modifier = modifier.bringIntoViewOnFocus().onFocusChanged {
            isFocused = it.isFocused
            if (!it.isFocused) commit()
        },
        singleLine = true,
        isError = text.isNotEmpty() && !isValid,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = railFieldColors(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RailSettingsSheet(rankTargetMmr: Int, performanceMode: Boolean, showDeadlineResultNotifications: Boolean, soundEnabled: Boolean, soundVolume: Float, onUpdatePerformanceMode: (Boolean) -> Unit, onUpdateDeadlineResultNotifications: (Boolean) -> Unit, onUpdateSoundEnabled: (Boolean) -> Unit, onUpdateSoundVolume: (Float) -> Unit, onDismiss: () -> Unit, onSave: (Int) -> Unit, onOpenHints: () -> Unit, sans: FontFamily) {
    var value by remember(rankTargetMmr) { mutableStateOf(rankTargetMmr.toString()) }
    // Local while dragging; persisted only on release so the slider doesn't write per-frame.
    var volume by remember(soundVolume) { mutableStateOf(soundVolume) }
    val sfx = LocalSoundEffects.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = RailColors.sheet) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Settings", color = RailColors.text, fontFamily = sans, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Performance mode", color = RailColors.text, fontFamily = sans, fontSize = 14.sp)
                    Text("Disables animations and decorative visuals", color = RailColors.faint, fontFamily = sans, fontSize = 12.sp)
                }
                Switch(
                    checked = performanceMode,
                    onCheckedChange = onUpdatePerformanceMode,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = RailColors.bg,
                        checkedTrackColor = RailColors.green,
                        uncheckedThumbColor = RailColors.dim,
                        uncheckedTrackColor = RailColors.field,
                        uncheckedBorderColor = RailColors.fieldBorder,
                    ),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Deadline results", color = RailColors.text, fontFamily = sans, fontSize = 14.sp)
                    Text("Points lost and rank changes", color = RailColors.faint, fontFamily = sans, fontSize = 12.sp)
                }
                Switch(
                    checked = showDeadlineResultNotifications,
                    onCheckedChange = onUpdateDeadlineResultNotifications,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = RailColors.bg,
                        checkedTrackColor = RailColors.green,
                        uncheckedThumbColor = RailColors.dim,
                        uncheckedTrackColor = RailColors.field,
                        uncheckedBorderColor = RailColors.fieldBorder,
                    ),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Sound effects", color = RailColors.text, fontFamily = sans, fontSize = 14.sp)
                    Text("Completions, rank-ups and reminders", color = RailColors.faint, fontFamily = sans, fontSize = 12.sp)
                }
                Switch(
                    checked = soundEnabled,
                    onCheckedChange = onUpdateSoundEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = RailColors.bg,
                        checkedTrackColor = RailColors.green,
                        uncheckedThumbColor = RailColors.dim,
                        uncheckedTrackColor = RailColors.field,
                        uncheckedBorderColor = RailColors.fieldBorder,
                    ),
                )
            }
            Slider(
                value = volume,
                onValueChange = { volume = it },
                onValueChangeFinished = {
                    onUpdateSoundVolume(volume)
                    // Mirror immediately so the preview plays at the new level; the ViewModel's
                    // settings collector re-applies the same value once the write lands.
                    sfx.volume = volume
                    sfx.play(SoundId.COMPLETE_POP)
                },
                enabled = soundEnabled,
                colors = SliderDefaults.colors(
                    thumbColor = RailColors.green,
                    activeTrackColor = RailColors.green,
                    inactiveTrackColor = RailColors.field,
                    disabledThumbColor = RailColors.dim,
                    disabledActiveTrackColor = RailColors.field,
                    disabledInactiveTrackColor = RailColors.field,
                ),
            )
            Text("Rank target MMR", color = RailColors.dim, fontFamily = sans, fontSize = 13.sp)
            OutlinedTextField(value = value, onValueChange = { value = it.filter(Char::isDigit) }, label = { Text("Target") }, singleLine = true, colors = railFieldColors())
            OutlinedButton(onClick = onOpenHints, modifier = Modifier.fillMaxWidth()) { Text("Hints", color = RailColors.text) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Cancel", color = RailColors.dim) }
                Button(
                    onClick = { value.toIntOrNull()?.let(onSave) },
                    enabled = value.toIntOrNull() != null,
                    colors = ButtonDefaults.buttonColors(containerColor = RailColors.green, contentColor = RailColors.bg),
                ) { Text("Save") }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RailHintsSheet(onDismiss: () -> Unit, sans: FontFamily) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = RailColors.sheet) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Hints", color = RailColors.text, fontFamily = sans, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            AppHints.all.forEach { Text("• $it", color = RailColors.dim, fontFamily = sans, fontSize = 14.sp) }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun railFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = RailColors.text,
    unfocusedTextColor = RailColors.text,
    focusedBorderColor = RailColors.green,
    unfocusedBorderColor = RailColors.fieldBorder,
    focusedLabelColor = RailColors.dim,
    unfocusedLabelColor = RailColors.faint,
    cursorColor = RailColors.green,
)

@Composable
private fun railChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = RailColors.green.copy(alpha = 0.2f),
    selectedLabelColor = RailColors.green,
    labelColor = RailColors.dim,
    containerColor = RailColors.field,
)

@Composable
private fun inheritedChipColors(inherited: Boolean) = FilterChipDefaults.filterChipColors(
    selectedContainerColor = (if (inherited) RailColors.warning else RailColors.green).copy(alpha = 0.18f),
    selectedLabelColor = if (inherited) RailColors.warning else RailColors.green,
    labelColor = RailColors.dim,
    containerColor = RailColors.field,
)

@Composable
private fun InheritedLabel(sans: FontFamily) {
    Text("Inherited", color = RailColors.warning, fontFamily = sans, fontSize = 13.sp)
}

@Composable
private fun Modifier.bringIntoViewOnFocus(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    return bringIntoViewRequester(requester).onFocusChanged { focusState ->
        if (focusState.isFocused) scope.launch { requester.bringIntoView() }
    }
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
