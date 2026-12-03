package com.upigo.app.data.repository

import com.upigo.app.data.local.dao.AcademicRecordDao
import com.upigo.app.data.local.dao.ClassScheduleDao
import com.upigo.app.data.local.dao.ExamDao
import com.upigo.app.data.local.dao.StudentProfileDao
import com.upigo.app.data.local.dao.TaskDao
import com.upigo.app.data.local.preferences.UserPreferencesDataStore
import com.upigo.app.data.remote.CloudConfigProvider
import com.upigo.app.data.sync.NetworkMonitor
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.domain.model.SyncOutcome
import com.upigo.app.domain.model.SyncSummary
import com.upigo.app.domain.model.ThemeMode
import com.upigo.app.domain.model.UserSettings
import com.upigo.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val userPreferencesDataStore: UserPreferencesDataStore,
    private val cloudConfigProvider: CloudConfigProvider,
    private val networkMonitor: NetworkMonitor,
    private val syncCoordinator: SyncCoordinator,
    private val studentProfileDao: StudentProfileDao,
    private val classScheduleDao: ClassScheduleDao,
    private val examDao: ExamDao,
    private val taskDao: TaskDao,
    private val academicRecordDao: AcademicRecordDao
) : SettingsRepository {

    override fun observeSettings(): Flow<UserSettings> = userPreferencesDataStore.settingsFlow

    override fun observeSyncSummary(): Flow<SyncSummary> {
        val totalPendingFlow = combine(
            studentProfileDao.observePendingCount(),
            classScheduleDao.observePendingCount(),
            examDao.observePendingCount(),
            taskDao.observePendingCount(),
            academicRecordDao.observePendingCount()
        ) { profiles, schedules, exams, tasks, academic ->
            profiles + schedules + exams + tasks + academic
        }

        return combine(
            totalPendingFlow,
            userPreferencesDataStore.settingsFlow,
            networkMonitor.isOnline,
            syncCoordinator.lastOutcome
        ) { pendingCount, settings, isOnline, lastOutcome ->
            SyncSummary(
                pendingCount = pendingCount,
                lastSyncTimestamp = settings.lastSyncTimestamp,
                isCloudConfigured = cloudConfigProvider.isCloudConfigured,
                isOnline = isOnline,
                lastOutcome = lastOutcome
            )
        }
    }

    override suspend fun updateInstitutionName(name: String) {
        userPreferencesDataStore.updateInstitutionName(name)
    }

    override suspend fun updateThemeMode(mode: ThemeMode) {
        userPreferencesDataStore.updateThemeMode(mode)
    }

    override suspend fun updateReminderLeadMinutes(minutes: Int) {
        userPreferencesDataStore.updateReminderLeadMinutes(minutes)
    }

    override suspend fun triggerManualSync(): SyncOutcome {
        if (cloudConfigProvider.isCloudConfigured && !networkMonitor.isCurrentlyOnline()) {
            return SyncOutcome.Offline
        }
        return syncCoordinator.syncPending()
    }
}
