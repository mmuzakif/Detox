package com.ironlock.detox.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ironlock.detox.domain.LockEngine

class LockCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        LockEngine(applicationContext).ensureServiceRunningIfLocked()
        return Result.success()
    }
}
