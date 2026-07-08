package com.todo.wear.impl

import android.content.Context
import com.google.android.gms.wearable.Wearable
import com.todo.wear.WatchCommandSender
import kotlinx.coroutines.tasks.await

class WearMessageSender(private val context: Context) : WatchCommandSender {
    private val messageClient = Wearable.getMessageClient(context)
    private val nodeClient = Wearable.getNodeClient(context)

    override suspend fun sendSuccess(itemId: String) {
        send("/todo/success", itemId)
    }

    override suspend fun sendFail(itemId: String) {
        send("/todo/fail", itemId)
    }

    private suspend fun send(path: String, itemId: String) {
        val nodes = nodeClient.connectedNodes.await()
        val phoneNode = nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull() ?: return
        messageClient.sendMessage(phoneNode.id, path, itemId.toByteArray(Charsets.UTF_8)).await()
    }
}
