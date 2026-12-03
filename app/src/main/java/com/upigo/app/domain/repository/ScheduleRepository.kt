package com.upigo.app.domain.repository

import com.upigo.app.domain.model.ClassSchedule
import kotlinx.coroutines.flow.Flow

interface ScheduleRepository {
    fun observeAllSchedules(): Flow<List<ClassSchedule>>
    fun observeSchedulesByDay(dayOfWeek: Int): Flow<List<ClassSchedule>>
    suspend fun getScheduleById(id: String): ClassSchedule?
    suspend fun upsertSchedule(schedule: ClassSchedule): Result<Unit>
    suspend fun deleteSchedule(id: String): Result<Unit>
}
