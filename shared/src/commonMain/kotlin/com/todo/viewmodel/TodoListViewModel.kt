package com.todo.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.todo.model.TodoItem
import com.todo.repository.TodoRepository
import com.todo.sync.Syncer
import com.benasher44.uuid.uuid4
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock

data class UiState(
    val items: List<TodoItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

class TodoListViewModel(
    private val repo: TodoRepository,
    private val syncEngine: Syncer,
) : ViewModel() {

    val uiState: StateFlow<UiState> = repo.observeAll()
        .map { UiState(items = it) }
        .catch { emit(UiState(error = it.message)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState(loading = true))

    fun addItem(title: String, notes: String = "") {
        if (title.isBlank()) return
        val now = Clock.System.now().toEpochMilliseconds()
        viewModelScope.launch {
            repo.upsert(
                TodoItem(
                    id = uuid4().toString(),
                    title = title.trim(),
                    notes = notes,
                    createdAt = now,
                    updatedAt = now,
                )
            )
        }
    }

    fun toggleDone(item: TodoItem) {
        viewModelScope.launch {
            repo.upsert(
                item.copy(
                    done = !item.done,
                    updatedAt = Clock.System.now().toEpochMilliseconds(),
                )
            )
        }
    }

    fun deleteItem(id: String) {
        viewModelScope.launch {
            repo.softDelete(id, Clock.System.now().toEpochMilliseconds())
        }
    }

    fun sync() {
        viewModelScope.launch {
            runCatching { syncEngine.sync() }
        }
    }
}
