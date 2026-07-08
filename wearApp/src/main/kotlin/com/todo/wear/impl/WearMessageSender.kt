package com.todo.wear.impl

import android.content.Context
import com.google.android.gms.wearable.Wearable
import com.todo.wear.WatchCommandSender
import kotlinx.coroutines.tasks.await

/**
 * Real implementation: sends toggle commands to the phone via MessageClient.
 * Thin wrapper — all logic is in WatchActionHandler (testable without GMS).
 */
class WearMessageSender(private val context: Context) : WatchCommandSender {
    private val messageClient = Wearable.getMessageClient(context)
    private val nodeClient = Wearable.getNodeClient(context)

    override suspend fun sendToggle(itemId: String) {
        val nodes = nodeClient.connectedNodes.await()
        val phoneNode = nodes.firstOrNull { it.isNearby } ?: nodes.firstOrNull() ?: return
        messageClient.sendMessage(
            phoneNode.id,
            "/todo/toggle",
            itemId.toByteArray(Charsets.UTF_8),
        ).await()
    }
}
