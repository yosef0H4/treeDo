package com.todo

import com.todo.sync.Syncer

class FakeSyncEngine : Syncer {
    var syncCallCount = 0
    override suspend fun sync() {
        syncCallCount++
    }
}
