package com.todo.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.benasher44.uuid.uuid4
import com.todo.model.RecurringTaskScheduler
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
)

data class UiState(
    val mainItems: List<MainTaskUi> = emptyList(),
    val editorItems: List<TodoItem> = emptyList(),
    val endOfDayMinutes: Int = TodoRepository.DEFAULT_END_OF_DAY_MINUTES,
    val mode: ScreenMode = ScreenMode.MAIN,
    val loading: Boolean = false,
    val error: String? = null,
)

class TodoListViewModel(
    private val repo: TodoRepository,
    private val syncEngine: Syncer,
) : ViewModel() {
    private val mode = kotlinx.coroutines.flow.MutableStateFlow(ScreenMode.MAIN)
    private val endOfDayMinutes = kotlinx.coroutines.flow.MutableStateFlow(TodoRepository.DEFAULT_END_OF_DAY_MINUTES)

    val uiState: StateFlow<UiState> = combine(repo.observeAll(), repo.observeEditorItems(), mode, endOfDayMinutes) { mainItems, editorItems, mode, endOfDay ->
        val now = Clock.System.now().toEpochMilliseconds()
        val sortedMainItems = mainItems.sortedWith(
            compareBy<TodoItem> {
                RecurringTaskScheduler.logicalDeadline(
                    dueAtMillis = it.nextDueAt,
                    scheduledTimeMinutes = it.scheduledTimeMinutes,
                    endOfDayMinutes = endOfDay,
                    nowMillis = now,
                ).logicalDayOffset
            }.thenBy { it.nextDueAt }
        )
        UiState(
            mainItems = sortedMainItems.map {
                MainTaskUi(
                    it,
                    RecurringTaskScheduler.formatCountdown(
                        dueAtMillis = it.nextDueAt,
                        scheduledTimeMinutes = it.scheduledTimeMinutes,
                        endOfDayMinutes = endOfDay,
                        nowMillis = now,
                    ),
                )
            },
            editorItems = editorItems,
            endOfDayMinutes = endOfDay,
            mode = mode,
        )
    }
        .catch { emit(UiState(error = it.message)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState(loading = true))

    init {
        loadSettings()
        refreshOverdueTasks()
    }

    fun setMode(screenMode: ScreenMode) {
        mode.value = screenMode
    }

    fun addItem(title: String, hour: Int, minute: Int) {
        if (title.isBlank()) return
        val now = Clock.System.now().toEpochMilliseconds()
        val scheduledTimeMinutes = RecurringTaskScheduler.minutesFromHourMinute(hour, minute)
        viewModelScope.launch {
            repo.upsert(
                TodoItem(
                    id = uuid4().toString(),
                    title = title.trim(),
                    scheduledTimeMinutes = scheduledTimeMinutes,
                    nextDueAt = RecurringTaskScheduler.nextDueAt(scheduledTimeMinutes, endOfDayMinutes.value, now),
                    createdAt = now,
                    updatedAt = now,
                )
            )
        }
    }

    fun updateItem(item: TodoItem, title: String, hour: Int, minute: Int) {
        if (title.isBlank()) return
        val now = Clock.System.now().toEpochMilliseconds()
        val scheduledTimeMinutes = RecurringTaskScheduler.minutesFromHourMinute(hour, minute)
        viewModelScope.launch {
            repo.upsert(
                item.copy(
                    title = title.trim(),
                    scheduledTimeMinutes = scheduledTimeMinutes,
                    nextDueAt = RecurringTaskScheduler.nextDueAt(scheduledTimeMinutes, endOfDayMinutes.value, now),
                    updatedAt = now,
                )
            )
        }
    }

    fun updateEndOfDay(hour: Int, minute: Int) {
        val minutesValue = RecurringTaskScheduler.minutesFromHourMinute(hour, minute)
        viewModelScope.launch {
            repo.setEndOfDayMinutes(minutesValue)
            endOfDayMinutes.value = minutesValue
        }
    }

    fun markSuccess(item: TodoItem) = advanceItem(item)

    fun markFail(item: TodoItem) = advanceItem(item)

    private fun advanceItem(item: TodoItem) {
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            val current = repo.getById(item.id) ?: return@launch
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
            repo.getAllItems()
                .filter { !it.deleted }
                .map { RecurringTaskScheduler.rollForwardIfOverdue(it, now) }
                .filter { it.updatedAt == now }
                .forEach { repo.upsert(it) }
        }
    }

    fun sync() {
        refreshOverdueTasks()
        viewModelScope.launch {
            runCatching { syncEngine.sync() }
        }
    }

    private fun loadSettings() {
        viewModelScope.launch {
            endOfDayMinutes.value = repo.getEndOfDayMinutes()
        }
    }
}
