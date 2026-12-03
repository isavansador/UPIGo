package com.upigo.app.domain.repository

import com.upigo.app.domain.model.SyncOutcome
import com.upigo.app.domain.model.SyncSummary
import com.upigo.app.domain.model.ThemeMode
import com.upigo.app.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeSettings(): Flow<UserSettings>
    fun observeSyncSummary(): Flow<SyncSummary>
    suspend fun updateInstitutionName(name: String)
    suspend fun updateThemeMode(mode: ThemeMode)
    suspend fun updateReminderLeadMinutes(minutes: Int)
    suspend fun triggerManualSync(): SyncOutcome
}
