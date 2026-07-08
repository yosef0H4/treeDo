package com.todo.android.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.todo.sync.PhoneSyncCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * Receives commands from the watch (e.g. user toggled an item).
 * Thin wrapper — all logic lives in PhoneSyncCoordinator (testable without GMS).
 */
class PhoneWearListenerService : WearableListenerService() {

    private val coordinator: PhoneSyncCoordinator by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(event: MessageEvent) {
        when (event.path) {
            "/todo/toggle" -> {
                val itemId = String(event.data, Charsets.UTF_8)
                scope.launch { coordinator.handleWatchToggle(itemId) }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
