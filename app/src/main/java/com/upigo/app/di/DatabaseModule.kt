package com.upigo.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.upigo.app.data.local.UpigoDatabase
import com.upigo.app.data.local.dao.AcademicRecordDao
import com.upigo.app.data.local.dao.ClassScheduleDao
import com.upigo.app.data.local.dao.ExamDao
import com.upigo.app.data.local.dao.StudentProfileDao
import com.upigo.app.data.local.dao.TaskDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideUpigoDatabase(
        @ApplicationContext context: Context
    ): UpigoDatabase = Room.databaseBuilder(
        context,
        UpigoDatabase::class.java,
        UpigoDatabase.DATABASE_NAME
    )
        .addMigrations(
            UpigoDatabase.MIGRATION_1_2,
            UpigoDatabase.MIGRATION_2_3
        )
        .build()

    @Provides
    fun provideStudentProfileDao(db: UpigoDatabase): StudentProfileDao = db.studentProfileDao()

    @Provides
    fun provideClassScheduleDao(db: UpigoDatabase): ClassScheduleDao = db.classScheduleDao()

    @Provides
    fun provideExamDao(db: UpigoDatabase): ExamDao = db.examDao()

    @Provides
    fun provideTaskDao(db: UpigoDatabase): TaskDao = db.taskDao()

    @Provides
    fun provideAcademicRecordDao(db: UpigoDatabase): AcademicRecordDao = db.academicRecordDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile("upigo_preferences") }
    )
}
