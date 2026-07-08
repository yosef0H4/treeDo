package com.todo.android

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.todo.sync.SyncEngine
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class SyncWorker(ctx: Context, params: WorkerParameters) :
    CoroutineWorker(ctx, params), KoinComponent {

    private val syncEngine: SyncEngine by inject()

    override suspend fun doWork(): Result = runCatching {
        syncEngine.sync()
    }.fold(onSuccess = { Result.success() }, onFailure = { Result.retry() })
}
