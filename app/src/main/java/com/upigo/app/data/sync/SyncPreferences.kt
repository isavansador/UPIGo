package com.upigo.app.data.sync

interface SyncPreferences {
    suspend fun getLastSyncTimestamp(): Long
    suspend fun setLastSyncTimestamp(timestampMillis: Long)
}
