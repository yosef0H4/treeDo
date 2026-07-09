package com.todo.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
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
    LaunchedEffect(Unit) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.sync() }
    }

    MaterialTheme {
        when {
            uiState.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            uiState.mainItems.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No tasks") }
            else -> ScalingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item { ListHeader { Text("Tasks") } }
                item {
                    val current = uiState.mainItems.first()
                    Chip(
                        modifier = Modifier.fillMaxSize(),
                        onClick = { scope.launch { actionHandler.markSuccess(current.item) } },
                        colors = ChipDefaults.primaryChipColors(),
                        label = { Text(current.item.title, maxLines = 2) },
                        secondaryLabel = { Text(current.countdown) },
                    )
                }
                item {
                    Button(onClick = { scope.launch { actionHandler.markFail(uiState.mainItems.first().item) } }) { Text(">> Skip") }
            }
                item {
                    Text(uiState.rankProgress.rank.name.replace('_', ' '), style = MaterialTheme.typography.caption2)
                }
                item {
                    CircularProgressIndicator(progress = uiState.rankProgress.progress)
                }
            }
        }
    }
}
