package com.todo.wear.impl

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import com.todo.model.TodoItem
import com.todo.sync.WatchDataReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.koin.android.ext.android.inject

/**
 * Receives item list pushes from the phone via DataClient.
 * Thin wrapper — all logic lives in WatchDataReceiver (testable without GMS).
 */
class WatchDataLayerService : WearableListenerService() {

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }

    private val receiver: WatchDataReceiver by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDataChanged(events: DataEventBuffer) {
        for (event in events) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path == "/todo/items"
            ) {
                val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                val itemsJson = dataMap.getString("items_json") ?: continue
                val items = json.decodeFromString<List<TodoItem>>(itemsJson)
                scope.launch { receiver.applyItems(items) }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
