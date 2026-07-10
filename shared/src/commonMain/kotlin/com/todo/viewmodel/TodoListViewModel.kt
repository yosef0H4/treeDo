package com.todo.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.benasher44.uuid.uuid4
import com.todo.model.AppSettings
import com.todo.model.DAY_ROOT_ID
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

enum class ScreenMode { MAIN, EDITOR }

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
    val showEmptyTaskFolderWarning: Boolean,
    val basePoints: Int,
    val rarityLabel: String,
    val rarityToken: String,
    val currentDescendantTitle: String? = null,
    val currentDescendantRarityLabel: String? = null,
    val activePathIds: Set<String> = emptySet(),
)

data class UiState(
    val mainItems: List<MainTaskUi> = emptyList(),
    val editorItems: List<EditorTaskUi> = emptyList(),
    val rankProgress: RankProgress = RankingSystem.progress(RankingProfile()),
    val settings: AppSettings = AppSettings(),
    val mode: ScreenMode = ScreenMode.MAIN,
    val loading: Boolean = false,
    val error: String? = null,
    val currentTaskTitle: String? = null,
    val currentTaskRarityLabel: String? = null,
    val currentTaskPathIds: Set<String> = emptySet(),
)

class TodoListViewModel(
    private val repo: TodoStore,
    private val syncEngine: Syncer,
) : ViewModel() {
    private val mode = MutableStateFlow(ScreenMode.MAIN)
    private val profile = MutableStateFlow(RankingProfile())
    private val settings = MutableStateFlow(AppSettings())
    private val mutationMutex = Mutex()
    private val advancingItemIds = mutableSetOf<String>()

    val uiState: StateFlow<UiState> = combine(repo.observeItems(), mode, profile, settings) { items, mode, profile, settings ->
        val now = Clock.System.now().toEpochMilliseconds()
        val points = RankingSystem.basePointsByTask(items)
        val representativeLeaves = TaskTree.currentRepresentativeLeaves(items)
        val mainItems = representativeLeaves
            .take(4)
            .map {
                MainTaskUi(
                    item = it,
                    countdown = RecurringTaskScheduler.formatCountdown(it.nextDueAt ?: now, now),
                    basePoints = points[it.id] ?: 0,
                    rarityLabel = RankingSystem.rarityLabel(it.effectiveRarity),
                    rarityToken = it.effectiveRarity.name,
                )
            }
        val editorRows = TaskTree.visibleEditorRows(items).map {
            val representativePath = if (it.item.kind == NodeKind.TASK && it.canExpand) {
                TaskTree.currentRepresentativePath(items, it.item.id)
            } else {
                null
            }
            EditorTaskUi(
                item = it.item,
                depth = it.depth,
                isLeafTask = it.isLeafTask,
                canExpand = it.canExpand,
                showEmptyTaskFolderWarning = it.item.kind == NodeKind.TASK &&
                    it.canExpand &&
                    !TaskTree.hasActionableLeafDescendant(items, it.item.id),
                basePoints = points[it.item.id] ?: 0,
                rarityLabel = RankingSystem.rarityLabel(it.item.effectiveRarity),
                rarityToken = it.item.effectiveRarity.name,
                currentDescendantTitle = representativePath?.leaf?.title,
                currentDescendantRarityLabel = representativePath?.leaf?.let { leaf -> RankingSystem.rarityLabel(leaf.effectiveRarity) },
                activePathIds = representativePath?.pathIds ?: emptySet(),
            )
        }
        val currentTask = representativeLeaves.firstOrNull()
        // The day root is the task-folder for everything: this is the single continuous chain
        // from the root down to the globally most-urgent leaf, used to highlight that path.
        val dayRootPath = TaskTree.currentRepresentativePath(items, DAY_ROOT_ID)
        UiState(
            mainItems = mainItems,
            editorItems = editorRows,
            rankProgress = RankingSystem.progress(profile, settings.rankTargetMmr),
            settings = settings,
            mode = mode,
            currentTaskTitle = currentTask?.title,
            currentTaskRarityLabel = currentTask?.let { RankingSystem.rarityLabel(it.effectiveRarity) },
            currentTaskPathIds = dayRootPath?.pathIds ?: emptySet(),
        )
    }.catch { emit(UiState(error = it.message)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState(loading = true))

    init {
        viewModelScope.launch { repo.ensureDayRoot() }
        loadProfile()
        loadSettings()
        refreshOverdueTasks()
    }

    fun setMode(screenMode: ScreenMode) {
        mode.value = screenMode
    }

    fun addItem(parentId: String, kind: NodeKind, title: String, icon: String, explicitScheduledTimeMinutes: Int?, explicitRarity: TaskRarity?) {
        if (title.isBlank() || icon.isBlank()) return
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            val current = TaskTree.ensureDayRoot(repo.getAllItems(), now)
            val parent = current.firstOrNull { it.id == parentId } ?: return@launch
            val resolvedTime = explicitScheduledTimeMinutes ?: parent.effectiveScheduledTimeMinutes
            val resolvedRarity = explicitRarity ?: parent.effectiveRarity
            repo.upsert(
                TodoItem(
                    id = uuid4().toString(),
                    parentId = parentId,
                    title = title.trim(),
                    icon = icon.trim(),
                    kind = kind,
                    explicitScheduledTimeMinutes = explicitScheduledTimeMinutes,
                    effectiveScheduledTimeMinutes = resolvedTime,
                    nextDueAt = if (kind == NodeKind.TASK) RecurringTaskScheduler.nextDueAt(resolvedTime, now) else null,
                    explicitRarity = explicitRarity,
                    effectiveRarity = resolvedRarity,
                    isExpanded = false,
                    createdAt = now,
                    updatedAt = now,
                )
            )
            if (parentId == DAY_ROOT_ID) toggleExpanded(parentId, true)
        }
    }

    fun updateItem(item: TodoItem, title: String, kind: NodeKind, icon: String, explicitScheduledTimeMinutes: Int?, explicitRarity: TaskRarity?) {
        if (title.isBlank() || icon.isBlank()) return
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            repo.upsert(
                item.copy(
                    title = if (item.id == DAY_ROOT_ID) item.title else title.trim(),
                    icon = icon.trim(),
                    kind = if (item.id == DAY_ROOT_ID) item.kind else kind,
                    explicitScheduledTimeMinutes = if (item.id == DAY_ROOT_ID) (explicitScheduledTimeMinutes ?: item.explicitScheduledTimeMinutes) else explicitScheduledTimeMinutes,
                    explicitRarity = if (item.id == DAY_ROOT_ID) (explicitRarity ?: item.explicitRarity) else explicitRarity,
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

    fun markSuccess(item: TodoItem) = advanceItem(item, RankingSystem.OutcomeType.SUCCESS)

    fun markSkip(item: TodoItem) = advanceItem(item, RankingSystem.OutcomeType.MANUAL_SKIP)

    private fun advanceItem(item: TodoItem, outcomeType: RankingSystem.OutcomeType) {
        val now = Clock.System.now().toEpochMilliseconds()
        if (!synchronized(advancingItemIds) { advancingItemIds.add(item.id) }) return
        viewModelScope.launch {
            try {
                mutationMutex.withLock {
                    val currentItems = TaskTree.ensureDayRoot(repo.getAllItems(), now)
                    val current = currentItems.firstOrNull { it.id == item.id } ?: return@withLock
                    val basePoints = RankingSystem.basePointsByTask(currentItems)[current.id] ?: 0
                    val updatedProfile = RankingSystem.applyOutcome(repo.getProfile(), basePoints, outcomeType, settings.value.rankTargetMmr).copy(updatedAt = now)
                    repo.setProfile(updatedProfile)
                    profile.value = updatedProfile
                    val nextDue = current.nextDueAt?.let {
                        RecurringTaskScheduler.advanceToNextDay(current.effectiveScheduledTimeMinutes, it)
                    } ?: RecurringTaskScheduler.nextDueAt(current.effectiveScheduledTimeMinutes, now)
                    repo.upsert(current.copy(nextDueAt = nextDue, updatedAt = now))
                }
            } finally {
                synchronized(advancingItemIds) { advancingItemIds.remove(item.id) }
            }
        }
    }

    fun deleteItem(id: String) {
        if (id == DAY_ROOT_ID) return
        viewModelScope.launch {
            repo.softDeleteSubtree(id, Clock.System.now().toEpochMilliseconds())
        }
    }

    fun refreshOverdueTasks() {
        viewModelScope.launch {
            val now = Clock.System.now().toEpochMilliseconds()
            val currentItems = TaskTree.ensureDayRoot(repo.getAllItems(), now)
            var currentProfile = repo.getProfile()
            val basePoints = RankingSystem.basePointsByTask(currentItems)
            TaskTree.currentRepresentativeLeaves(currentItems).forEach { item ->
                if ((item.nextDueAt ?: Long.MAX_VALUE) <= now) {
                    currentProfile = RankingSystem.applyOutcome(
                        currentProfile,
                        basePoints[item.id] ?: 0,
                        RankingSystem.OutcomeType.TIMEOUT_FAIL,
                        settings.value.rankTargetMmr,
                    ).copy(updatedAt = now)
                    repo.setProfile(currentProfile)
                    repo.upsert(item.copy(nextDueAt = RecurringTaskScheduler.nextDueAt(item.effectiveScheduledTimeMinutes, now), updatedAt = now))
                }
            }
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
