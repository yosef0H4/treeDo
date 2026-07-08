package com.todo.android.wear

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.todo.model.TodoItem
import com.todo.wear.WearDataPusher
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AndroidWearDataPusher(private val context: Context) : WearDataPusher {
    private val dataClient = Wearable.getDataClient(context)

    override suspend fun pushItems(items: List<TodoItem>) {
        val json = Json.encodeToString(items)
        val request = PutDataMapRequest.create("/todo/items").apply {
            dataMap.putString("items_json", json)
            dataMap.putLong("ts", System.currentTimeMillis())
        }
        dataClient.putDataItem(request.asPutDataRequest().setUrgent()).await()
    }
}
