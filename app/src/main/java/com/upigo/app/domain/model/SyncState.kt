package com.upigo.app.domain.model

enum class SyncStatus {
    PENDING,
    SYNCED,
    ERROR
}

sealed interface SyncOutcome {
    data class Success(
        val pushedCount: Int,
        val pulledCount: Int,
        val mediaUploadedCount: Int,
        val timestamp: Long
    ) : SyncOutcome

    data class LocalOnly(val pendingCount: Int) : SyncOutcome

    data object AuthRequired : SyncOutcome

    data object Offline : SyncOutcome

    data class Failure(
        val message: String,
        val retryable: Boolean = true
    ) : SyncOutcome
}

data class SyncSummary(
    val pendingCount: Int,
    val lastSyncTimestamp: Long,
    val isCloudConfigured: Boolean,
    val isOnline: Boolean,
    val lastOutcome: SyncOutcome? = null
)
