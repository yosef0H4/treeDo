package com.todo.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.benasher44.uuid.uuid4
import com.todo.model.RankProgress
import com.todo.model.AppSettings
import com.todo.model.RankingProfile
import com.todo.model.RankingSystem
import com.todo.model.RecurringTaskScheduler
import com.todo.model.TaskRarity
import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import com.todo.sync.Syncer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    val basePoints: Int,
    val rarityLabel: String,
    val rarityToken: String,
)

data class UiState(
    val mainItems: List<MainTaskUi> = emptyList(),
    val editorItems: List<EditorTaskUi> = emptyList(),
    val rankProgress: RankProgress = RankingSystem.progress(RankingProfile()),
    val settings: AppSettings = AppSettings(),
    val mode: ScreenMode = ScreenMode.MAIN,
    val loading: Boolean = false,
    val error: String? = null,
)

class TodoListViewModel(
    private val repo: TodoRepository,
    private val syncEngine: Syncer,
) : ViewModel() {
    private val mode = kotlinx.coroutines.flow.MutableStateFlow(ScreenMode.MAIN)
    private val profile = kotlinx.coroutines.flow.MutableStateFlow(RankingProfile())
    private val settings = kotlinx.coroutines.flow.MutableStateFlow(AppSettings())

    val uiState: StateFlow<UiState> = combine(repo.observeAll(), repo.observeEditorItems(), mode, profile, settings) { mainItems, editorItems, mode, profile, settings ->
        val now = Clock.System.now().toEpochMilliseconds()
        val points = RankingSystem.basePointsByTask(repo.getAllItems())
        UiState(
            mainItems = mainItems.map {
                MainTaskUi(
                    item = it,
                    countdown = RecurringTaskScheduler.formatCountdown(it.nextDueAt, now),
                    basePoints = points[it.id] ?: 0,
                    rarityLabel = RankingSystem.rarityLabel(it.rarity),
                    rarityToken = it.rarity.name,
                )
            },
            editorItems = editorItems.map {
                EditorTaskUi(
                    item = it,
                    basePoints = points[it.id] ?: 0,
                    rarityLabel = RankingSystem.rarityLabel(it.rarity),
                    rarityToken = it.rarity.name,
                )
            },
            rankProgress = RankingSystem.progress(profile, settings.rankTargetMmr),
            settings = settings,
            mode = mode,
        )
    }
        .catch { emit(UiState(error = it.message)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState(loading = true))

    init {
        loadProfile()
        loadSettings()
        refreshOverdueTasks()
    }

    fun setMode(screenMode: ScreenMode) {
        mode.value = screenMode
    }

    fun addItem(title: String, hour: Int, minute: Int, rarity: TaskRarity = TaskRarity.RARE) {
        if (title.isBlank()) return
        val now = Clock.System.now().toEpochMilliseconds()
        val scheduledTimeMinutes = RecurringTaskScheduler.minutesFromHourMinute(hour, minute)
        viewModelScope.launch {
            repo.upsert(
                TodoItem(
                    id = uuid4().toString(),
                    title = title.trim(),
                    scheduledTimeMinutes = scheduledTimeMinutes,
                    nextDueAt = RecurringTaskScheduler.nextDueAt(scheduledTimeMinutes, now),
                    rarity = rarity,
                    createdAt = now,
                    updatedAt = now,
                )
            )
        }
    }

    fun updateItem(item: TodoItem, title: String, hour: Int, minute: Int, rarity: TaskRarity = item.rarity) {
        if (title.isBlank()) return
        val now = Clock.System.now().toEpochMilliseconds()
        val scheduledTimeMinutes = RecurringTaskScheduler.minutesFromHourMinute(hour, minute)
        viewModelScope.launch {
            repo.upsert(
                item.copy(
                    title = title.trim(),
                    scheduledTimeMinutes = scheduledTimeMinutes,
                    nextDueAt = RecurringTaskScheduler.nextDueAt(scheduledTimeMinutes, now),
                    rarity = rarity,
                    updatedAt = now,
                )
            )
        }
    }

    fun markSuccess(item: TodoItem) = advanceItem(item, succeeded = true)

    fun markFail(item: TodoItem) = advanceItem(item, outcomeType = RankingSystem.OutcomeType.MANUAL_SKIP)

    private fun advanceItem(item: TodoItem, succeeded: Boolean) =
        advanceItem(item, if (succeeded) RankingSystem.OutcomeType.SUCCESS else RankingSystem.OutcomeType.TIMEOUT_FAIL)

    private fun advanceItem(item: TodoItem, outcomeType: RankingSystem.OutcomeType) {
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            val current = repo.getById(item.id) ?: return@launch
            val basePoints = RankingSystem.basePointsByTask(repo.getAllItems())[current.id] ?: 0
            val updatedProfile = RankingSystem.applyOutcome(repo.getProfile(), basePoints, outcomeType, settings.value.rankTargetMmr).copy(updatedAt = now)
            repo.setProfile(updatedProfile)
            profile.value = updatedProfile
            val normalized = RecurringTaskScheduler.rollForwardIfOverdue(current, now)
            repo.upsert(
                normalized.copy(
                    nextDueAt = RecurringTaskScheduler.advanceToNextDay(
                        normalized.scheduledTimeMinutes,
                        normalized.nextDueAt,
                    ),
                    updatedAt = now,
                )
            )
        }
    }

    fun deleteItem(id: String) {
        viewModelScope.launch {
            repo.softDelete(id, Clock.System.now().toEpochMilliseconds())
        }
    }

    fun refreshOverdueTasks() {
        viewModelScope.launch {
            val now = Clock.System.now().toEpochMilliseconds()
            var currentProfile = repo.getProfile()
            val basePoints = RankingSystem.basePointsByTask(repo.getAllItems())
            repo.getAllItems()
                .filter { !it.deleted }
                .forEach { item ->
                    if (item.nextDueAt <= now) {
                        currentProfile = RankingSystem.applyOutcome(
                            currentProfile,
                            basePoints[item.id] ?: 0,
                            RankingSystem.OutcomeType.TIMEOUT_FAIL,
                            settings.value.rankTargetMmr,
                        ).copy(updatedAt = now)
                        repo.setProfile(currentProfile)
                    }
                    val normalized = RecurringTaskScheduler.rollForwardIfOverdue(item, now)
                    if (normalized.updatedAt == now) {
                        repo.upsert(normalized)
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
        viewModelScope.launch {
            profile.value = repo.getProfile()
        }
    }

    private fun loadSettings() {
        viewModelScope.launch {
            settings.value = repo.getSettings()
        }
    }
}
