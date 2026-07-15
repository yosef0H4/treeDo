package com.todo.android.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.todo.sync.PhoneSyncCoordinator
import com.todo.widget.TaskWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class PhoneWearListenerService : WearableListenerService() {
    private val coordinator: PhoneSyncCoordinator by inject()
    private val widgetUpdater: TaskWidgetUpdater by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(event: MessageEvent) {
        val itemId = String(event.data, Charsets.UTF_8)
        when (event.path) {
            "/todo/success" -> scope.launch {
                coordinator.handleWatchSuccess(itemId)
                widgetUpdater.refresh()
            }
            "/todo/fail" -> scope.launch {
                coordinator.handleWatchFail(itemId)
                widgetUpdater.refresh()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
