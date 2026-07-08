package com.todo.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material.*
import com.todo.model.TodoItem
import com.todo.sync.WatchActionHandler
import com.todo.viewmodel.TodoListViewModel
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WearTodoApp() }
    }
}

@Composable
fun WearTodoApp(
    viewModel: TodoListViewModel = koinInject(),
    actionHandler: WatchActionHandler = koinInject(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    // Trigger a server sync when activity resumes (rare; watch usually gets Data Layer pushes)
    LaunchedEffect(Unit) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.sync()
        }
    }

    MaterialTheme {
        when {
            uiState.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            uiState.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No tasks", style = MaterialTheme.typography.body2)
            }
            else -> ScalingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item { ListHeader { Text("Todo") } }
                items(uiState.items, key = { it.id }) { item ->
                    WearTodoChip(
                        item = item,
                        onToggle = { scope.launch { actionHandler.toggleDone(item) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun WearTodoChip(item: TodoItem, onToggle: () -> Unit) {
    Chip(
        modifier = Modifier.fillMaxWidth(),
        onClick = onToggle,
        colors = ChipDefaults.primaryChipColors(),
        label = {
            Text(
                item.title,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
                maxLines = 2,
            )
        },
        secondaryLabel = if (item.done) {
            { Text("Done", style = MaterialTheme.typography.caption3) }
        } else null,
    )
}
