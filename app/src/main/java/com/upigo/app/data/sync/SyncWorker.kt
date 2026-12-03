package com.upigo.app.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.upigo.app.domain.model.SyncOutcome
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val syncCoordinator: SyncCoordinator
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = when (val outcome = syncCoordinator.syncPending()) {
        is SyncOutcome.Success,
        is SyncOutcome.LocalOnly,
        SyncOutcome.AuthRequired -> Result.success()

        SyncOutcome.Offline ->
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()

        is SyncOutcome.Failure ->
            if (outcome.retryable && runAttemptCount < MAX_RETRY_ATTEMPTS) {
                Result.retry()
            } else {
                Result.failure()
            }
    }

    companion object {
        const val SYNC_WORK_NAME = "upigo_cloud_sync"
        private const val MAX_RETRY_ATTEMPTS = 3
    }
}
