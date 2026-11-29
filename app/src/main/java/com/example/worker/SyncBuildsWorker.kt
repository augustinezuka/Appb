package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.ForgeApkApp

class SyncBuildsWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ForgeApkApp ?: return Result.failure()
        val syncResult = app.container.repository.syncAllRepositories(
            allowAutoTrigger = true,
            notifyOnTerminal = true
        )
        return if (syncResult.isSuccess) {
            Result.success()
        } else {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
