package com.upigo.app.di

import com.upigo.app.core.notifications.ReminderHookImpl
import com.upigo.app.data.local.preferences.UserPreferencesDataStore
import com.upigo.app.data.repository.AcademicRepositoryImpl
import com.upigo.app.data.repository.AgendaRepositoryImpl
import com.upigo.app.data.repository.AuthRepositoryImpl
import com.upigo.app.data.repository.CredentialRepositoryImpl
import com.upigo.app.data.repository.ScheduleRepositoryImpl
import com.upigo.app.data.repository.SettingsRepositoryImpl
import com.upigo.app.data.sync.SyncPreferences
import com.upigo.app.domain.repository.AcademicRepository
import com.upigo.app.domain.repository.AgendaRepository
import com.upigo.app.domain.repository.AuthRepository
import com.upigo.app.domain.repository.CredentialRepository
import com.upigo.app.domain.repository.ReminderHook
import com.upigo.app.domain.repository.ScheduleRepository
import com.upigo.app.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindCredentialRepository(impl: CredentialRepositoryImpl): CredentialRepository

    @Binds
    @Singleton
    abstract fun bindScheduleRepository(impl: ScheduleRepositoryImpl): ScheduleRepository

    @Binds
    @Singleton
    abstract fun bindAgendaRepository(impl: AgendaRepositoryImpl): AgendaRepository

    @Binds
    @Singleton
    abstract fun bindAcademicRepository(impl: AcademicRepositoryImpl): AcademicRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindReminderHook(impl: ReminderHookImpl): ReminderHook

    @Binds
    @Singleton
    abstract fun bindSyncPreferences(impl: UserPreferencesDataStore): SyncPreferences
}
