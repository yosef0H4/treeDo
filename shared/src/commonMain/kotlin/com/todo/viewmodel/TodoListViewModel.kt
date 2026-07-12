package com.todo.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.benasher44.uuid.uuid4
import com.todo.model.AppSettings
import com.todo.model.DAY_ROOT_ID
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
import com.todo.sync.Syncer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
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
    val countdown: String,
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
    val currentDescendantRarityLabel: String? = null,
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

data class UiState(
    val mainItems: List<MainTaskUi> = emptyList(),
    val sharedItems: List<MainTaskUi> = emptyList(),
    val rootMainItems: Map<String, List<MainTaskUi>> = emptyMap(),
    val editorItems: List<EditorTaskUi> = emptyList(),
    /** Precomputed sibling worlds let the editor stage a destination while a page gesture is in flight. */
    val editorItemsByWorld: Map<String, List<EditorTaskUi>> = emptyMap(),
    val rankProgress: RankProgress = RankingSystem.progress(RankingProfile()),
    val settings: AppSettings = AppSettings(),
    val mode: ScreenMode = ScreenMode.MAIN,
    val loading: Boolean = false,
    val error: String? = null,
    val currentTaskTitle: String? = null,
    val currentTaskRarityLabel: String? = null,
    val currentTaskPathIds: Set<String> = emptySet(),
    val focusedEditorRootId: String? = null,
    val editorLocationPath: String = "./",
    val editorPathError: String? = null,
)

private data class UiInputs(
    val items: List<TodoItem>,
    val mode: ScreenMode,
    val profile: RankingProfile,
    val settings: AppSettings,
)

class TodoListViewModel(
    private val repo: TodoStore,
    private val syncEngine: Syncer,
) : ViewModel() {
    private val mode = MutableStateFlow(ScreenMode.MAIN)
    private val profile = MutableStateFlow(RankingProfile())
    private val settings = MutableStateFlow(AppSettings())
    private val clock = MutableStateFlow(Clock.System.now().toEpochMilliseconds())
    private val focusedEditorRootId = MutableStateFlow<String?>(null)
    private val editorPathError = MutableStateFlow<String?>(null)
    private val mutationMutex = Mutex()
    private val advancingItemIds = mutableSetOf<String>()

    private val uiInputs = combine(repo.observeItems(), mode, profile, settings) { items, mode, profile, settings ->
        UiInputs(items, mode, profile, settings)
    }

    val uiState: StateFlow<UiState> = combine(uiInputs, clock, focusedEditorRootId, editorPathError) { input, now, requestedFocusedRootId, pathError ->
        val (items, mode, profile, settings) = input
        val points = RankingSystem.basePointsByTask(items, now)
        val tree = TaskTree.resolve(items)
        val representativeLeaves = tree.representativeLeaves(rootId = null, now = now)
        fun project(leaves: List<TodoItem>, limit: Int) = leaves.take(limit).map {
                MainTaskUi(
                    item = it,
                    countdown = RecurringTaskScheduler.formatCountdown(it.nextDueAt ?: now, now),
                    basePoints = points[it.id] ?: 0,
                    rarityLabel = RankingSystem.rarityLabel(it.effectiveRarity),
                    rarityToken = it.effectiveRarity.name,
                )
            }
        val sharedItems = project(representativeLeaves, 4)
        val rootMainItems = ROOT_IDS_IN_EDITOR_ORDER.associateWith { rootId -> project(tree.representativeLeaves(rootId, now), 4) }
        val mainItems = sharedItems
        fun projectEditorRows(rootId: String?): List<EditorTaskUi> = TaskTree.visibleEditorRows(items, rootId).map {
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
                    !TaskTree.hasActionableLeafDescendant(items, it.item.id),
                basePoints = points[it.item.id] ?: 0,
                rarityLabel = RankingSystem.rarityLabel(displayRarity),
                rarityToken = displayRarity.name,
                currentDescendantTitle = representativePath?.leaf?.title,
                currentDescendantRarityLabel = representativePath?.leaf?.let { leaf -> RankingSystem.rarityLabel(leaf.effectiveRarity) },
                currentDescendantScheduledTimeMinutes = representativePath?.leaf?.effectiveScheduledTimeMinutes,
                activePathIds = representativePath?.pathIds ?: emptySet(),
                isCompleted = tree.isResolved(it.item, now),
                selectedRotationChildId = if (it.item.kind == NodeKind.ROTATING_FOLDER) tree.selectedChild(it.item)?.id else null,
                rotationChildOptions = if (it.item.kind == NodeKind.ROTATING_FOLDER) tree.rotationChildren(it.item).map { child -> RotationChildUi(child.id, child.title) } else emptyList(),
                canMoveUp = rotatingParent != null && siblingIndex > 0,
                canMoveDown = rotatingParent != null && siblingIndex >= 0 && siblingIndex < siblings.lastIndex,
                rotationSlotIndex = if (rotatingParent != null && siblingIndex >= 0) siblingIndex + 1 else null,
                isCurrentRotationSlot = currentRotationChildId == it.item.id,
                cadence = rootCadence(TaskTree.rootIdFor(items, it.item.id) ?: DAY_ROOT_ID),
            )
        }
        val validFocusedRootId = TaskTree.validFocusedEditorRootId(items, requestedFocusedRootId)
        val worldRoots = listOf<String?>(null) + tree.activeItems
            .filter { TaskTree.validFocusedEditorRootId(items, it.id) != null }
            .map { it.id }
        val editorItemsByWorld = worldRoots.associate { rootId ->
            (rootId ?: BASE_EDITOR_WORLD_KEY) to projectEditorRows(rootId)
        }
        val editorRows = editorItemsByWorld[validFocusedRootId ?: BASE_EDITOR_WORLD_KEY].orEmpty()
        val currentTask = representativeLeaves.firstOrNull()
        // The day root is the task-folder for everything: this is the single continuous chain
        // from the root down to the globally most-urgent leaf, used to highlight that path.
        val dayRootPath = TaskTree.currentRepresentativePath(items, DAY_ROOT_ID)
        UiState(
            mainItems = mainItems,
            sharedItems = sharedItems,
            rootMainItems = rootMainItems,
            editorItems = editorRows,
            editorItemsByWorld = editorItemsByWorld,
            rankProgress = RankingSystem.progress(profile, settings.rankTargetMmr),
            settings = settings,
            mode = mode,
            currentTaskTitle = currentTask?.title,
            currentTaskRarityLabel = currentTask?.let { RankingSystem.rarityLabel(it.effectiveRarity) },
            currentTaskPathIds = dayRootPath?.pathIds ?: emptySet(),
            focusedEditorRootId = validFocusedRootId,
            editorLocationPath = TaskTree.editorLocationPath(items, validFocusedRootId),
            editorPathError = pathError,
        )
    }.catch { emit(UiState(error = it.message)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState(loading = true))

    init {
        viewModelScope.launch { repo.ensureDayRoot() }
        loadProfile()
        loadSettings()
        refreshOverdueTasks()
        viewModelScope.launch {
            while (true) {
                delay(60_000)
                clock.value = Clock.System.now().toEpochMilliseconds()
                refreshOverdueTasks()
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

    fun addItem(parentId: String, kind: NodeKind, title: String, icon: String?, explicitScheduledTimeMinutes: Int?, explicitRarity: TaskRarity?, explicitVanished: Boolean? = null, explicitScheduledDay: Int? = null) {
        if (title.isBlank() || icon?.isBlank() == true) return
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            val current = TaskTree.ensureRoots(repo.getAllItems(), now)
            val parent = current.firstOrNull { it.id == parentId } ?: return@launch
            if (parent.kind == NodeKind.TASK) return@launch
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
            if (parentId in ROOT_IDS_IN_EDITOR_ORDER) toggleExpanded(parentId, true)
        }
    }

    fun updateItem(item: TodoItem, title: String, kind: NodeKind, icon: String, explicitScheduledTimeMinutes: Int?, explicitRarity: TaskRarity?, explicitVanished: Boolean? = null, deleteChildren: Boolean = false, explicitScheduledDay: Int? = null) {
        if (title.isBlank() || icon.isBlank()) return
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            val current = TaskTree.ensureRoots(repo.getAllItems(), now)
            val hasChildren = current.any { it.parentId == item.id && !it.deleted }
            if (item.id !in ROOT_IDS_IN_EDITOR_ORDER && kind == NodeKind.TASK && hasChildren && !deleteChildren) return@launch
            if (item.id !in ROOT_IDS_IN_EDITOR_ORDER && kind == NodeKind.TASK && hasChildren) {
                current.filter { it.id in TaskTree.subtreeIds(current, item.id) && it.id != item.id }
                    .forEach { repo.upsert(it.copy(deleted = true, updatedAt = now)) }
            }
            repo.upsert(
                item.copy(
                    title = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) item.title else title.trim(),
                    icon = icon.trim(),
                    kind = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) item.kind else kind,
                    explicitScheduledTimeMinutes = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) (explicitScheduledTimeMinutes ?: item.explicitScheduledTimeMinutes) else explicitScheduledTimeMinutes,
                    explicitScheduledDay = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) (explicitScheduledDay ?: item.explicitScheduledDay) else explicitScheduledDay,
                    explicitRarity = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) (explicitRarity ?: item.explicitRarity) else explicitRarity,
                    explicitVanished = if (item.id in ROOT_IDS_IN_EDITOR_ORDER) (explicitVanished ?: item.explicitVanished) else explicitVanished,
                    updatedAt = now,
                )
            )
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
                val now = Clock.System.now().toEpochMilliseconds()
                val items = repo.getAllItems()
                val tree = TaskTree.resolve(items)
                val rotator = tree.byId[rotatorId] ?: return@withLock
                if (rotator.kind != NodeKind.ROTATING_FOLDER || tree.children(rotatorId).none { it.id == childId }) return@withLock
                repo.upsert(rotator.copy(rotationCurrentChildId = childId, rotationCycleStartedAt = now, rotationAvailableAt = null, updatedAt = now))
            }
        }
    }

    fun moveItem(itemId: String, delta: Int) {
        if (delta == 0) return
        viewModelScope.launch {
            mutationMutex.withLock {
                val now = Clock.System.now().toEpochMilliseconds()
                val tree = TaskTree.resolve(repo.getAllItems())
                val item = tree.byId[itemId] ?: return@withLock
                val parent = item.parentId?.let(tree.byId::get) ?: return@withLock
                if (parent.kind != NodeKind.ROTATING_FOLDER) return@withLock
                val siblings = tree.rotationChildren(parent)
                val from = siblings.indexOfFirst { it.id == itemId }
                val to = (from + if (delta < 0) -1 else 1).coerceIn(0, siblings.lastIndex)
                if (from < 0 || from == to) return@withLock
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

    fun markSuccess(item: TodoItem) = advanceItem(item, RankingSystem.OutcomeType.SUCCESS)

    fun markSkip(item: TodoItem) = advanceItem(item, RankingSystem.OutcomeType.MANUAL_SKIP)

    private fun advanceItem(item: TodoItem, outcomeType: RankingSystem.OutcomeType) {
        val now = Clock.System.now().toEpochMilliseconds()
        if (!synchronized(advancingItemIds) { advancingItemIds.add(item.id) }) return
        viewModelScope.launch {
            try {
                mutationMutex.withLock {
                    val currentItems = TaskTree.ensureRoots(repo.getAllItems(), now)
                    val current = currentItems.firstOrNull { it.id == item.id } ?: return@withLock
                    // Reject a stale gesture/message for an occurrence that already advanced.
                    if (current.nextDueAt != item.nextDueAt || current.lastOutcomeAt != item.lastOutcomeAt) return@withLock
                    val basePoints = RankingSystem.basePointsByTask(currentItems)[current.id] ?: 0
                    val updatedProfile = RankingSystem.applyOutcome(repo.getProfile(), basePoints, outcomeType, settings.value.rankTargetMmr).copy(updatedAt = now)
                    repo.setProfile(updatedProfile)
                    profile.value = updatedProfile
                    repo.replaceAll(TaskTree.recompute(TaskTree.resolveLeafOutcome(currentItems, current.id, now), now))
                }
            } finally {
                synchronized(advancingItemIds) { advancingItemIds.remove(item.id) }
            }
        }
    }

    fun deleteItem(id: String) {
        if (id in ROOT_IDS_IN_EDITOR_ORDER) return
        viewModelScope.launch {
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

    fun refreshOverdueTasks() {
        viewModelScope.launch {
            val now = Clock.System.now().toEpochMilliseconds()
            val currentItems = TaskTree.ensureRoots(repo.getAllItems(), now)
            var currentProfile = repo.getProfile()
            val basePoints = RankingSystem.basePointsByTask(currentItems, now)
            var mutationItems = currentItems
            TaskTree.resolve(currentItems).timeoutEligibleLeaves(rootId = null, now = now).forEach { item ->
                if ((item.nextDueAt ?: Long.MAX_VALUE) <= now) {
                    currentProfile = RankingSystem.applyOutcome(
                        currentProfile,
                        basePoints[item.id] ?: 0,
                        RankingSystem.OutcomeType.TIMEOUT_FAIL,
                        settings.value.rankTargetMmr,
                    ).copy(updatedAt = now)
                    mutationItems = TaskTree.resolveLeafOutcome(mutationItems, item.id, now)
                }
            }
            repo.setProfile(currentProfile)
            repo.replaceAll(TaskTree.recompute(mutationItems, now))
            profile.value = currentProfile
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
            val updatedSettings = AppSettings(rankTargetMmr = sanitized, updatedAt = now)
            repo.setSettings(updatedSettings)
            settings.value = updatedSettings
            val normalizedProfile = RankingSystem.normalize(repo.getProfile().rank, repo.getProfile().rankMmr, repo.getProfile().updatedAt, sanitized)
            repo.setProfile(normalizedProfile)
            profile.value = normalizedProfile
        }
    }

    private fun loadProfile() {
        viewModelScope.launch { profile.value = repo.getProfile() }
    }

    private fun loadSettings() {
        viewModelScope.launch { settings.value = repo.getSettings() }
    }
}
