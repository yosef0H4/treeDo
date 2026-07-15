package com.todo.wear

import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.HorizontalPageIndicator
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PageIndicatorState
import androidx.wear.compose.material.Text
import com.todo.model.DAY_ROOT_ID
import com.todo.model.MONTH_ROOT_ID
import com.todo.model.WEEK_ROOT_ID
import com.todo.sync.WatchActionHandler
import com.todo.viewmodel.MainTaskUi
import com.todo.viewmodel.TodoListViewModel
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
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
            else -> {
                val pages = listOf(
                    WatchPage("Shared", uiState.sharedItems, showsRank = true),
                    WatchPage("Daily", uiState.rootMainItems[DAY_ROOT_ID].orEmpty()),
                    WatchPage("Weekly", uiState.rootMainItems[WEEK_ROOT_ID].orEmpty()),
                    WatchPage("Monthly", uiState.rootMainItems[MONTH_ROOT_ID].orEmpty()),
                )
                val pagerState = rememberPagerState(initialPage = 0, pageCount = { pages.size })
                val pageIndicatorState = remember(pagerState) {
                    object : PageIndicatorState {
                        override val pageOffset: Float get() = pagerState.currentPageOffsetFraction
                        override val selectedPage: Int get() = pagerState.currentPage
                        override val pageCount: Int get() = pages.size
                    }
                }
                Box(Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        WatchTaskPage(
                            page = pages[page],
                            rankProgress = uiState.rankProgress,
                            onSuccess = { task -> scope.launch { actionHandler.markSuccess(task.item) } },
                            onSkip = { task -> scope.launch { actionHandler.markSkip(task.item) } },
                        )
                    }
                    HorizontalPageIndicator(
                        pageIndicatorState = pageIndicatorState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp),
                    )
                }
            }
        }
    }
}

private data class WatchPage(
    val title: String,
    val tasks: List<MainTaskUi>,
    val showsRank: Boolean = false,
)

@Composable
private fun WatchTaskPage(
    page: WatchPage,
    rankProgress: com.todo.model.RankProgress,
    onSuccess: (MainTaskUi) -> Unit,
    onSkip: (MainTaskUi) -> Unit,
) {
    val current = page.tasks.firstOrNull()
    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item { ListHeader { Text(page.title) } }
        if (page.showsRank) {
            item {
                Text(rankProgress.rank.name.replace('_', ' '), style = MaterialTheme.typography.caption2)
            }
            item {
                CircularProgressIndicator(progress = rankProgress.progress)
            }
        }
        if (current == null) {
            item { Text("No tasks") }
        } else {
            item {
                Chip(
                    modifier = Modifier.fillMaxSize(),
                    onClick = { onSuccess(current) },
                    colors = ChipDefaults.primaryChipColors(),
                    label = { Text(current.item.title, maxLines = 2) },
                    secondaryLabel = {
                        Text(
                            if (current.item.effectiveVanished) "✦ ${current.countdown}" else current.countdown,
                        )
                    },
                )
            }
            item {
                Button(onClick = { onSkip(current) }) { Text(">> Skip") }
            }
        }
    }
}
