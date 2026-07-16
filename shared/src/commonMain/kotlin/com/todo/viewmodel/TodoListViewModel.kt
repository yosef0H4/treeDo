package com.todo.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.benasher44.uuid.uuid4
import com.todo.model.AppSettings
import com.todo.model.DAY_ROOT_ID
import com.todo.model.DeadlineUrgency
import com.todo.model.ROOT_IDS_IN_EDITOR_ORDER
import com.todo.model.rootCadence
import com.todo.model.RootCadence
import com.todo.model.NodeKind
import com.todo.model.RankProgress
import com.todo.model.RankingProfile
import com.todo.model.RankingSystem
import com.todo.model.RecurringTaskScheduler
import com.todo.model.TaskRarity
import com.todo.model.TaskTree
import com.todo.model.TodoItem
import com.todo.repository.TodoStore
import com.todo.reminders.NoOpReminderScheduler
import com.todo.reminders.ReminderScheduler
import com.todo.sound.NoOpSoundPlayer
import com.todo.sound.SoundEffects
import com.todo.sound.SoundId
import com.todo.sync.Syncer
import com.todo.widget.NoOpTaskWidgetUpdater
import com.todo.widget.TaskWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

enum class ScreenMode { MAIN, EDITOR }
const val BASE_EDITOR_WORLD_KEY = ""

data class MainTaskUi(
    val item: TodoItem,
    val parentTitle: String?,
    val parentIcon: String?,
    val countdown: String,
    val deadlineUrgency: DeadlineUrgency,
    val basePoints: Int,
    val rarityLabel: String,
    val rarityToken: String,
)

data class EditorTaskUi(
    val item: TodoItem,
    val depth: Int,
    val isLeafTask: Boolean,
    val canExpand: Boolean,
    val hasChildren: Boolean = false,
    val showEmptyTaskFolderWarning: Boolean,
    val basePoints: Int,
    val rarityLabel: String,
    val rarityToken: String,
    val currentDescendantTitle: String? = null,
    val currentDescendantRarityToken: String? = null,
    val currentDescendantScheduledTimeMinutes: Int? = null,
    val activePathIds: Set<String> = emptySet(),
    val isCompleted: Boolean = false,
    val selectedRotationChildId: String? = null,
    val rotationChildOptions: List<RotationChildUi> = emptyList(),
    val canMoveUp: Boolean = false,
    val canMoveDown: Boolean = false,
    val rotationSlotIndex: Int? = null,
    val isCurrentRotationSlot: Boolean = false,
    val cadence: RootCadence = RootCadence.DAILY,
)

data class RotationChildUi(val id: String, val title: String)

data class TaskLocationUi(
    val id: String,
    val parentId: String?,
    val title: String,
    val path: String,
    val icon: String,
    val effectiveScheduledTimeMinutes: Int,
    val effectiveRarity: TaskRarity,
    val effectiveVanished: Boolean,
    val effectiveReminderOffsetsMinutes: List<Int> = emptyList(),
)

data class TaskNameUi(val id: String, val parentId: String?, val title: String)

data class UiState(
    val mainItems: List<MainTaskUi> = emptyList(),
    val sharedItems: List<MainTaskUi> = emptyList(),
    val rootMainItems: Map<String, List<MainTaskUi>> = emptyMap(),
    val editorItems: List<EditorTaskUi> = emptyList(),
    /** Precomputed sibling worlds let the editor stage a destination while a page gesture is in flight. */
    val editorItemsByWorld: Map<String, List<EditorTaskUi>> = emptyMap(),
    val taskLocations: List<TaskLocationUi> = emptyList(),
    val taskNames: List<TaskNameUi> = emptyList(),
    val rankProgress: RankProgress = RankingSystem.progress(RankingProfile()),
    val settings: AppSettings = AppSettings(),
    val mode: ScreenMode = ScreenMode.MAIN,
    val loading: Boolean = false,
    val error: String? = null,
    val currentTaskTitle: String? = null,
    val currentTaskPathIds: Set<String> = emptySet(),
    val focusedEditorRootId: String? = null,
    val editorLocationPath: String = "./",
    val editorPathError: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val lastQuickAddParentId: String = DAY_ROOT_ID,
)

private data class UiInputs(
    val items: List<TodoItem>,
    val mode: ScreenMode,
    val profile: RankingProfile,
    val settings: AppSettings,
    val lastQuickAddParentId: String,
)

class TodoListViewModel(
    private val repo: TodoStore,
    private val syncEngine: Syncer,
    private val reminderScheduler: ReminderScheduler = NoOpReminderScheduler,
    private val taskWidgetUpdater: TaskWidgetUpdater = NoOpTaskWidgetUpdater,
    private val soundEffects: SoundEffects = SoundEffects(NoOpSoundPlayer),
) : ViewModel() {
    private val mode = MutableStateFlow(ScreenMode.MAIN)
    private val profile = MutableStateFlow(RankingProfile())
    private val settings = MutableStateFlow(AppSettings())
    private val clock = MutableStateFlow(Clock.System.now().toEpochMilliseconds())
    private val focusedEditorRootId = MutableStateFlow<String?>(null)
    private val editorPathError = MutableStateFlow<String?>(null)
    private val lastQuickAddParentId = MutableStateFlow(DAY_ROOT_ID)
    private val mutationMutex = Mutex()
    private val advancingItemIds = mutableSetOf<String>()
    private val undoManager = UndoManager()

    /**
     * Captures a pre-mutation snapshot and records it only if [block] actually changed
     * something. Must be called while holding [mutationMutex] so snapshot + mutation are
     * atomic against the minute tick and sync. Automatic mutations (timeouts, sync pulls,
     * expansion toggles) deliberately do NOT record — failure must stay costly, and view
     * state is noise.
     */
    private suspend fun recordingUndo(label: String, block: suspend () -> Unit) {
        val before = UndoSnapshot(label, repo.getAllItems(), repo.getProfile())
        block()
        if (repo.getAllItems() != before.items || repo.getProfile() != before.profile) {
            undoManager.record(before)
        }
    }

    fun undo() = applyHistorySnapshot { current -> undoManager.popUndo(current) }

    fun redo() = applyHistorySnapshot { current -> undoManager.popRedo(current) }

    private fun applyHistorySnapshot(pop: (UndoSnapshot) -> UndoSnapshot?) {
        viewModelScope.launch {
            mutationMutex.withLock {
                val now = Clock.System.now().toEpochMilliseconds()
                val current = UndoSnapshot("state", repo.getAllItems(), repo.getProfile())
                val snapshot = pop(current) ?: return@withLock
                restoreSnapshot(repo, snapshot, now)?.let { profile.value = it }
            }
        }
    }

    private val uiInputs = combine(repo.observeItems(), mode, profile, settings, lastQuickAddParentId) { items, mode, profile, settings, lastParent ->
        UiInputs(items, mode, profile, settings, lastParent)
    }

    private val undoAvailability = combine(undoManager.canUndo, undoManager.canRedo) { u, r -> u to r }

    val uiState: StateFlow<UiState> = combine(uiInputs, clock, focusedEditorRootId, editorPathError, undoAvailability) { input, now, requestedFocusedRootId, pathError, undoFlags ->
        val (items, mode, profile, settings, savedLastParent) = input
        val tree = TaskTree.resolve(items)
        val points = RankingSystem.basePointsByTask(tree, now)
        val representativeLeaves = tree.representativeLeaves(rootId = null, now = now)
        fun project(leaves: List<TodoItem>, limit: Int) = leaves.take(limit).map {
                val parent = it.parentId?.let(tree.byId::get)
                MainTaskUi(
                    item = it,
                    parentTitle = parent?.title,
                    parentIcon = parent?.icon,
                    countdown = RecurringTaskScheduler.formatCountdown(it.nextDueAt ?: now, now),
                    deadlineUrgency = RecurringTaskScheduler.deadlineUrgency(it.nextDueAt ?: now, now),
                    basePoints = points[it.id] ?: 0,
                    rarityLabel = RankingSystem.rarityLabel(it.effectiveRarity),
                    rarityToken = it.effectiveRarity.name,
                )
            }
        val sharedItems = project(representativeLeaves, 4)
        val rootMainItems = ROOT_IDS_IN_EDITOR_ORDER.associateWith { rootId -> project(tree.representativeLeaves(rootId, now), 4) }
        val mainItems = sharedItems
        fun projectEditorRows(rootId: String?): List<EditorTaskUi> = TaskTree.visibleEditorRows(tree, rootId).map {
            val representativePath = if ((it.item.kind == NodeKind.TASK_FOLDER || it.item.kind == NodeKind.ROTATING_FOLDER) && it.canExpand) {
                tree.representativePath(it.item, now)
            } else {
                null
            }
            val rotatingParent = it.item.parentId?.let(tree.byId::get)?.takeIf { parent -> parent.kind == NodeKind.ROTATING_FOLDER }
            val siblings = rotatingParent?.let(tree::rotationChildren).orEmpty()
            val siblingIndex = siblings.indexOfFirst { sibling -> sibling.id == it.item.id }
            val currentRotationChildId = rotatingParent?.let(tree::selectedChild)?.id
            val displayRarity = if (it.item.kind == NodeKind.ROTATING_FOLDER) tree.scoringRarity(it.item, now) else it.item.effectiveRarity
            EditorTaskUi(
                item = it.item,
                depth = it.depth,
                isLeafTask = it.isLeafTask,
                canExpand = it.canExpand,
                hasChildren = it.hasChildren,
                showEmptyTaskFolderWarning = it.item.kind == NodeKind.TASK_FOLDER &&
                    it.hasChildren &&
                    !tree.hasActionableLeafDescendant(it.item.id),
                basePoints = points[it.item.id] ?: 0,
                rarityLabel = RankingSystem.rarityLabel(displayRarity),
                rarityToken = displayRarity.name,
                currentDescendantTitle = representativePath?.leaf?.title,
                currentDescendantRarityToken = representativePath?.leaf?.effectiveRarity?.name,
                currentDescendantScheduledTimeMinutes = representativePath?.leaf?.effectiveScheduledTimeMinutes,
                activePathIds = representativePath?.pathIds ?: emptySet(),
                isCompleted = tree.isResolved(it.item, now),
                selectedRotationChildId = if (it.item.kind == NodeKind.ROTATING_FOLDER) tree.selectedChild(it.item)?.id else null,
                rotationChildOptions = if (it.item.kind == NodeKind.ROTATING_FOLDER) tree.rotationChildren(it.item).map { child -> RotationChildUi(child.id, child.title) } else emptyList(),
                canMoveUp = rotatingParent != null && siblingIndex > 0,
                canMoveDown = rotatingParent != null && siblingIndex >= 0 && siblingIndex < siblings.lastIndex,
                rotationSlotIndex = if (rotatingParent != null && siblingIndex >= 0) siblingIndex + 1 else null,
                isCurrentRotationSlot = currentRotationChildId == it.item.id,
                cadence = rootCadence(tree.rootIdFor(it.item.id) ?: DAY_ROOT_ID),
            )
        }
        val validFocusedRootId = TaskTree.validFocusedEditorRootId(items, requestedFocusedRootId)
        val editorRows = projectEditorRows(validFocusedRootId)
        // Only worlds reachable in one pager gesture are staged: the base tree, the focused
        // world and its ancestor chain (back-drag), and container rows visible in the focused
        // world (forward-drag). Projecting every folder world was the pipeline's biggest cost.
        val worldRoots = buildList<String?> {
            add(null)
            var cursor: String? = validFocusedRootId
            while (cursor != null) {
                add(cursor)
                cursor = tree.byId[cursor]?.parentId
            }
            editorRows.forEach { row -> if (!row.isLeafTask && row.item.id != validFocusedRootId) add(row.item.id) }
        }.distinct()
        val editorItemsByWorld = worldRoots.associate { rootId ->
            (rootId ?: BASE_EDITOR_WORLD_KEY) to if (rootId == validFocusedRootId) editorRows else projectEditorRows(rootId)
        }
        val currentTask = representativeLeaves.firstOrNull()
        val taskLocations = tree.activeItems
            .filter { it.kind != NodeKind.TASK }
            .map { item ->
                TaskLocationUi(
                    id = item.id,
                    parentId = item.parentId,
                    title = item.title,
                    path = TaskTree.editorLocationPath(items, item.id).removePrefix("./").removeSuffix("/"),
                    icon = item.icon,
                    effectiveScheduledTimeMinutes = item.effectiveScheduledTimeMinutes,
                    effectiveRarity = item.effectiveRarity,
                    effectiveVanished = item.effectiveVanished,
                    effectiveReminderOffsetsMinutes = item.effectiveReminderOffsetsMinutes,
                )
            }
            .sortedBy { it.path }
        // The day root is the task-folder for everything: this is the single continuous chain
        // from the root down to the globally most-urgent leaf, used to highlight that path.
        val dayRootPath = tree.byId[DAY_ROOT_ID]?.let { tree.representativePath(it, now) }
        UiState(
            mainItems = mainItems,
            sharedItems = sharedItems,
            rootMainItems = rootMainItems,
            editorItems = editorRows,
            editorItemsByWorld = editorItemsByWorld,
            taskLocations = taskLocations,
            taskNames = tree.activeItems.map { TaskNameUi(it.id, it.parentId, it.title) },
            rankProgress = RankingSystem.progress(profile, settings.rankTargetMmr),
            settings = settings,
            mode = mode,
            currentTaskTitle = currentTask?.title,
            currentTaskPathIds = dayRootPath?.pathIds ?: emptySet(),
            focusedEditorRootId = validFocusedRootId,
            editorLocationPath = TaskTree.editorLocationPath(items, validFocusedRootId),
            editorPathError = pathError,
            canUndo = undoFlags.first,
            canRedo = undoFlags.second,
            lastQuickAddParentId = savedLastParent.takeIf { id -> taskLocations.any { it.id == id } } ?: DAY_ROOT_ID,
        )
    }.catch { emit(UiState(error = it.message)) }
        // The projection above is pure but heavy; keep it off the main thread.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState(loading = true))

    init {
        viewModelScope.launch { repo.ensureDayRoot() }
        viewModelScope.launch { reminderScheduler.requestPermissionsOnLaunch() }
        viewModelScope.launch {
            repo.observeItems().collect { items ->
                reminderScheduler.reconcile(items, Clock.System.now().toEpochMilliseconds())
                taskWidgetUpdater.refresh()
            }
        }
        loadProfile()
        loadSettings()
        viewModelScope.launch {
            combine(profile, settings) { _, _ -> Unit }.collect { taskWidgetUpdater.refresh() }
        }
        viewModelScope.launch {
            settings.collect {
                soundEffects.enabled = it.soundEnabled
                soundEffects.volume = it.soundVolume
            }
        }
        viewModelScope.launch { lastQuickAddParentId.value = repo.getLastQuickAddParentId() ?: DAY_ROOT_ID }
        refreshOverdueTasks()
        viewModelScope.launch {
            while (true) {
                delay(60_000)
                clock.value = Clock.System.now().toEpochMilliseconds()
                refreshOverdueTasks()
                reminderScheduler.reconcile(repo.getAllItems(), clock.value)
            }
        }
    }

    fun setMode(screenMode: ScreenMode) {
        mode.value = screenMode
    }

    fun setFocusedEditorRoot(id: String?) {
        focusedEditorRootId.value = id
    }

    fun navigateEditorPath(rawPath: String) {
        viewModelScope.launch {
            val target = TaskTree.resolveEditorPath(repo.getAllItems(), rawPath)
            if (target == null && rawPath.trim() !in setOf(".", "./")) editorPathError.value = "Path not found or not a folder"
            else {
                focusedEditorRootId.value = target
                editorPathError.value = null
            }
        }
    }

    fun backFocusedEditorRoot() {
        val currentId = focusedEditorRootId.value ?: return
        viewModelScope.launch {
            val parentId = repo.getById(currentId)?.parentId
        focusedEditorRootId.value = parentId?.takeUnless { it in ROOT_IDS_IN_EDITOR_ORDER }
        }
    }

    fun addItem(parentId: String, kind: NodeKind, title: String, icon: String?, explicitScheduledTimeMinutes: Int?, explicitRarity: TaskRarity?, explicitVanished: Boolean? = null, explicitScheduledDay: Int? = null, explicitReminderOffsetsMinutes: List<Int>? = null) {
        if (!TaskTree.isValidTitle(title) || icon?.isBlank() == true) return
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            mutationMutex.withLock {
            recordingUndo("add task") {
            val current = TaskTree.ensureRoots(repo.getAllItems(), now)
            val parent = current.firstOrNull { it.id == parentId } ?: return@recordingUndo
            if (parent.kind == NodeKind.TASK) return@recordingUndo
            val resolvedIcon = icon ?: parent.icon
            val resolvedTime = explicitScheduledTimeMinutes ?: parent.effectiveScheduledTimeMinutes
            val resolvedDay = explicitScheduledDay ?: parent.effectiveScheduledDay
            val cadence = rootCadence(TaskTree.rootIdFor(current, parentId) ?: DAY_ROOT_ID)
            val resolvedRarity = explicitRarity ?: parent.effectiveRarity
            val nextPosition = if (parent.kind == NodeKind.ROTATING_FOLDER) {
                current.filter { it.parentId == parentId && !it.deleted }
                    .mapNotNull { it.sortPosition }.maxOrNull()?.plus(1)
                    ?: current.count { it.parentId == parentId && !it.deleted }.toLong()
            } else {
                null
            }
            repo.upsert(
                TodoItem(
                    id = uuid4().toString(),
                    parentId = parentId,
                    title = title.trim(),
                    icon = resolvedIcon.trim(),
                    kind = kind,
                    explicitScheduledTimeMinutes = explicitScheduledTimeMinutes,
                    effectiveScheduledTimeMinutes = resolvedTime,
                    explicitScheduledDay = explicitScheduledDay,
                    effectiveScheduledDay = resolvedDay,
                    nextDueAt = if (kind == NodeKind.TASK) RecurringTaskScheduler.nextDueAt(cadence, resolvedDay, resolvedTime, now) else null,
                    explicitReminderOffsetsMinutes = explicitReminderOffsetsMinutes,
                    effectiveReminderOffsetsMinutes = explicitReminderOffsetsMinutes ?: parent.effectiveReminderOffsetsMinutes,
                    explicitRarity = explicitRarity,
                    effectiveRarity = resolvedRarity,
                    explicitVanished = explicitVanished,
                    effectiveVanished = explicitVanished ?: parent.effectiveVanished,
                    isExpanded = false,
                    createdAt = now,
                    updatedAt = now,
                    sortPosition = nextPosition,
                )
            )
            // Inline (not via toggleExpanded's own coroutine) so the expansion lands inside
            // this undo step's snapshot window instead of racing it.
            if (parentId in ROOT_IDS_IN_EDITOR_ORDER) {
                repo.getById(parentId)?.takeIf { !it.isExpanded }?.let {
                    repo.upsert(it.copy(isExpanded = true, updatedAt = now))
                }
            }
            }
            }
        }
    }

    fun updateItem(item: TodoItem, newParentId: String?, title: String, kind: NodeKind, icon: String, explicitScheduledTimeMinutes: Int?, explicitRarity: TaskRarity?, explicitVanished: Boolean? = null, deleteChildren: Boolean = false, explicitScheduledDay: Int? = null, explicitReminderOffsetsMinutes: List<Int>? = item.explicitReminderOffsetsMinutes) {
        if (!TaskTree.isValidTitle(title) || icon.isBlank()) return
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            mutationMutex.withLock {
            recordingUndo("edit task") {
            val current = TaskTree.ensureRoots(repo.getAllItems(), now)
            val destinationId = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) null else newParentId ?: item.parentId
            val destination = destinationId?.let { id -> current.firstOrNull { it.id == id && !it.deleted } }
            val subtreeIds = TaskTree.subtreeIds(current, item.id)
            val sourceCadence = rootCadence(TaskTree.rootIdFor(current, item.id) ?: DAY_ROOT_ID)
            val destinationCadence = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) sourceCadence
            else rootCadence(TaskTree.rootIdFor(current, destinationId ?: DAY_ROOT_ID) ?: DAY_ROOT_ID)
            val cadenceChanged = sourceCadence != destinationCadence
            if (item.id !in ROOT_IDS_IN_EDITOR_ORDER && (destination == null || destination.kind == NodeKind.TASK || destination.id in subtreeIds)) return@recordingUndo
            if (TaskTree.hasSiblingTitle(current, destinationId, title, excludingId = item.id)) return@recordingUndo
            val hasChildren = current.any { it.parentId == item.id && !it.deleted }
            if (item.id !in ROOT_IDS_IN_EDITOR_ORDER && kind == NodeKind.TASK && hasChildren && !deleteChildren) return@recordingUndo
            if (item.id !in ROOT_IDS_IN_EDITOR_ORDER && kind == NodeKind.TASK && hasChildren) {
                current.filter { it.id in TaskTree.subtreeIds(current, item.id) && it.id != item.id }
                    .forEach { repo.upsert(it.copy(deleted = true, updatedAt = now)) }
            }
            val updated = item.copy(
                    parentId = destinationId,
                    title = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) item.title else title.trim(),
                    icon = icon.trim(),
                    kind = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) item.kind else kind,
                    explicitScheduledTimeMinutes = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) (explicitScheduledTimeMinutes ?: item.explicitScheduledTimeMinutes) else explicitScheduledTimeMinutes,
                    // A weekly weekday and a monthly day-of-month share an Int but not a meaning.
                    // Moving across roots therefore returns the subtree to the destination root's day.
                    explicitScheduledDay = if (cadenceChanged) null else if (item.id in ROOT_IDS_IN_EDITOR_ORDER) (explicitScheduledDay ?: item.explicitScheduledDay) else explicitScheduledDay,
                    explicitRarity = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) (explicitRarity ?: item.explicitRarity) else explicitRarity,
                    explicitVanished = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) (explicitVanished ?: item.explicitVanished) else explicitVanished,
                    explicitReminderOffsetsMinutes = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) explicitReminderOffsetsMinutes ?: item.explicitReminderOffsetsMinutes else explicitReminderOffsetsMinutes,
                    // Reparenting can change cadence and every inherited scheduling value.
                    nextDueAt = if (destinationId != item.parentId && item.kind == NodeKind.TASK) null else item.nextDueAt,
                    sortPosition = if (destination?.kind == NodeKind.ROTATING_FOLDER) {
                        current.filter { it.parentId == destinationId && !it.deleted && it.id != item.id }
                            .mapNotNull { it.sortPosition }.maxOrNull()?.plus(1) ?: 0L
                    } else null,
                    updatedAt = now,
                )
            val scheduleChanged = updated.explicitScheduledTimeMinutes != item.explicitScheduledTimeMinutes ||
                updated.explicitScheduledDay != item.explicitScheduledDay
            if (destinationId == item.parentId) {
                if (scheduleChanged) {
                    val desired = current.map { node ->
                        when {
                            node.id == item.id -> updated.copy(nextDueAt = if (updated.kind == NodeKind.TASK) null else updated.nextDueAt)
                            node.id in subtreeIds && node.kind == NodeKind.TASK -> node.copy(nextDueAt = null, updatedAt = now)
                            else -> node
                        }
                    }
                    repo.replaceAll(TaskTree.recompute(desired, now))
                } else repo.upsert(updated)
            } else {
                val oldParent = item.parentId?.let { id -> current.firstOrNull { it.id == id } }
                val replacementRotationChildId = if (oldParent?.kind == NodeKind.ROTATING_FOLDER && oldParent.rotationCurrentChildId == item.id) {
                    current.filter { it.parentId == oldParent.id && !it.deleted && it.id != item.id }
                        .sortedWith(compareBy<TodoItem> { it.sortPosition ?: Long.MAX_VALUE }.thenBy { it.createdAt }).firstOrNull()?.id
                } else oldParent?.rotationCurrentChildId
                val desired = current.filterNot { it.deleted }.map { node ->
                    when {
                        node.id == item.id -> updated
                        node.id in subtreeIds && node.kind == NodeKind.TASK -> node.copy(
                            explicitScheduledDay = if (cadenceChanged) null else node.explicitScheduledDay,
                            nextDueAt = null,
                            updatedAt = now,
                        )
                        node.id in subtreeIds && cadenceChanged -> node.copy(explicitScheduledDay = null, updatedAt = now)
                        node.id == oldParent?.id && node.kind == NodeKind.ROTATING_FOLDER -> node.copy(
                            rotationCurrentChildId = replacementRotationChildId,
                            rotationCycleStartedAt = if (replacementRotationChildId != node.rotationCurrentChildId) now else node.rotationCycleStartedAt,
                            rotationAvailableAt = if (replacementRotationChildId != node.rotationCurrentChildId) null else node.rotationAvailableAt,
                            updatedAt = now,
                        )
                        else -> node
                    }
                }
                repo.replaceAll(TaskTree.recompute(desired, now))
            }
            }
            }
        }
    }

    fun toggleExpanded(id: String, expanded: Boolean? = null) {
        viewModelScope.launch {
            val item = repo.getById(id) ?: return@launch
            repo.upsert(item.copy(isExpanded = expanded ?: !item.isExpanded, updatedAt = Clock.System.now().toEpochMilliseconds()))
        }
    }

    fun setRotationChild(rotatorId: String, childId: String) {
        viewModelScope.launch {
            mutationMutex.withLock {
                recordingUndo("select rotation") {
                    val now = Clock.System.now().toEpochMilliseconds()
                    val items = repo.getAllItems()
                    val tree = TaskTree.resolve(items)
                    val rotator = tree.byId[rotatorId] ?: return@recordingUndo
                    if (rotator.kind != NodeKind.ROTATING_FOLDER || tree.children(rotatorId).none { it.id == childId }) return@recordingUndo
                    repo.upsert(rotator.copy(rotationCurrentChildId = childId, rotationCycleStartedAt = now, rotationAvailableAt = null, updatedAt = now))
                }
            }
        }
    }

    fun moveItem(itemId: String, delta: Int) {
        if (delta == 0) return
        viewModelScope.launch {
            mutationMutex.withLock {
                recordingUndo("reorder rotation") {
                val now = Clock.System.now().toEpochMilliseconds()
                val tree = TaskTree.resolve(repo.getAllItems())
                val item = tree.byId[itemId] ?: return@recordingUndo
                val parent = item.parentId?.let(tree.byId::get) ?: return@recordingUndo
                if (parent.kind != NodeKind.ROTATING_FOLDER) return@recordingUndo
                val siblings = tree.rotationChildren(parent)
                val from = siblings.indexOfFirst { it.id == itemId }
                val to = (from + if (delta < 0) -1 else 1).coerceIn(0, siblings.lastIndex)
                if (from < 0 || from == to) return@recordingUndo
                // Normalize positions while swapping so legacy null positions become stable.
                val reordered = siblings.mapIndexed { index, sibling ->
                    val position = when (index) { from -> to.toLong(); to -> from.toLong(); else -> index.toLong() }
                    sibling.copy(sortPosition = position, updatedAt = now)
                }
                val reorderedById = reordered.associateBy { it.id }
                repo.replaceAll(tree.activeItems.map { reorderedById[it.id] ?: it })
                }
            }
        }
    }

    fun markSuccess(item: TodoItem) = advanceItem(item, RankingSystem.OutcomeType.SUCCESS)

    fun markSkip(item: TodoItem) = advanceItem(item, RankingSystem.OutcomeType.MANUAL_SKIP)

    private fun advanceItem(item: TodoItem, outcomeType: RankingSystem.OutcomeType) {
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            mutationMutex.withLock {
                if (!advancingItemIds.add(item.id)) return@withLock
                try {
                    recordingUndo(if (outcomeType == RankingSystem.OutcomeType.SUCCESS) "complete task" else "skip task") {
                        val currentItems = TaskTree.ensureRoots(repo.getAllItems(), now)
                        val current = currentItems.firstOrNull { it.id == item.id } ?: return@recordingUndo
                        // Reject a stale gesture/message for an occurrence that already advanced.
                        if (current.nextDueAt != item.nextDueAt || current.lastOutcomeAt != item.lastOutcomeAt) return@recordingUndo
                        val basePoints = RankingSystem.basePointsByTask(currentItems)[current.id] ?: 0
                        val updatedProfile = RankingSystem.applyOutcome(repo.getProfile(), basePoints, outcomeType, settings.value.rankTargetMmr).copy(updatedAt = now)
                        repo.setProfile(updatedProfile)
                        profile.value = updatedProfile
                        repo.replaceAll(TaskTree.recompute(TaskTree.resolveLeafOutcome(currentItems, current.id, now), now))
                    }
                } finally {
                    advancingItemIds.remove(item.id)
                }
            }
        }
    }

    fun deleteItem(id: String) {
        if (id in ROOT_IDS_IN_EDITOR_ORDER) return
        viewModelScope.launch {
            mutationMutex.withLock {
            recordingUndo("delete task") {
            val now = Clock.System.now().toEpochMilliseconds()
            val tree = TaskTree.resolve(repo.getAllItems())
            val removed = tree.byId[id]
            val parent = removed?.parentId?.let(tree.byId::get)
            val siblings = if (parent?.kind == NodeKind.ROTATING_FOLDER) {
                tree.rotationChildren(parent)
            } else {
                removed?.parentId?.let { tree.childrenByParent[it].orEmpty() }.orEmpty()
            }
            val removedIndex = siblings.indexOfFirst { it.id == id }
            val successor = if (siblings.size > 1 && removedIndex >= 0) siblings[(removedIndex + 1) % siblings.size].takeUnless { it.id == id } else null
            repo.softDeleteSubtree(id, now)
            if (parent?.kind == NodeKind.ROTATING_FOLDER && parent.rotationCurrentChildId == id) {
                repo.upsert(parent.copy(rotationCurrentChildId = successor?.id, rotationCycleStartedAt = now, updatedAt = now))
            }
            }
            }
        }
    }

    fun refreshOverdueTasks() {
        viewModelScope.launch {
            mutationMutex.withLock {
                val now = Clock.System.now().toEpochMilliseconds()
                val currentItems = TaskTree.ensureRoots(repo.getAllItems(), now)
                var currentProfile = repo.getProfile()
                val basePoints = RankingSystem.basePointsByTask(currentItems, now)
                var mutationItems = currentItems
                var penalized = false
                TaskTree.resolve(currentItems).timeoutEligibleLeaves(rootId = null, now = now).forEach { item ->
                    if ((item.nextDueAt ?: Long.MAX_VALUE) <= now) {
                        currentProfile = RankingSystem.applyOutcome(
                            currentProfile,
                            basePoints[item.id] ?: 0,
                            RankingSystem.OutcomeType.TIMEOUT_FAIL,
                            settings.value.rankTargetMmr,
                        ).copy(updatedAt = now)
                        mutationItems = TaskTree.resolveLeafOutcome(mutationItems, item.id, now)
                        penalized = true
                    }
                }
                // Only write the profile when something was actually penalized — an
                // unconditional write-back can clobber a profile change that landed after this
                // refresh read it.
                if (penalized) {
                    repo.setProfile(currentProfile)
                    profile.value = currentProfile
                    soundEffects.play(SoundId.FAIL)
                }
                repo.replaceAll(TaskTree.recompute(mutationItems, now))
            }
        }
    }

    fun sync() {
        refreshOverdueTasks()
        viewModelScope.launch {
            runCatching { syncEngine.sync() }.onSuccess {
                profile.value = repo.getProfile()
                settings.value = repo.getSettings()
            }
        }
    }

    fun updateRankTargetMmr(value: Int) {
        val sanitized = value.coerceAtLeast(1)
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            val updatedSettings = settings.value.copy(rankTargetMmr = sanitized, updatedAt = now)
            repo.setSettings(updatedSettings)
            settings.value = updatedSettings
            val normalizedProfile = RankingSystem.normalize(repo.getProfile().rank, repo.getProfile().rankMmr, repo.getProfile().updatedAt, sanitized)
            repo.setProfile(normalizedProfile)
            profile.value = normalizedProfile
        }
    }

    fun updatePerformanceMode(enabled: Boolean) {
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            val updatedSettings = settings.value.copy(performanceMode = enabled, updatedAt = now)
            repo.setSettings(updatedSettings)
            settings.value = updatedSettings
        }
    }

    fun updateDeadlineResultNotifications(enabled: Boolean) {
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            val updated = settings.value.copy(showDeadlineResultNotifications = enabled, updatedAt = now)
            repo.setSettings(updated)
            settings.value = updated
        }
    }

    fun updateSoundEnabled(enabled: Boolean) {
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            val updated = settings.value.copy(soundEnabled = enabled, updatedAt = now)
            repo.setSettings(updated)
            settings.value = updated
        }
    }

    fun updateSoundVolume(volume: Float) {
        val sanitized = volume.coerceIn(0f, 1f)
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            val updated = settings.value.copy(soundVolume = sanitized, updatedAt = now)
            repo.setSettings(updated)
            settings.value = updated
        }
    }

    fun rememberQuickAddParent(id: String) {
        viewModelScope.launch {
            val valid = repo.getById(id)?.takeIf { !it.deleted && it.kind != NodeKind.TASK } ?: return@launch
            repo.setLastQuickAddParentId(valid.id)
            lastQuickAddParentId.value = valid.id
        }
    }

    private fun loadProfile() {
        viewModelScope.launch { profile.value = repo.getProfile() }
    }

    private fun loadSettings() {
        viewModelScope.launch { settings.value = repo.getSettings() }
    }
}
