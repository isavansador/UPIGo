package com.upigo.app.domain.repository

import com.upigo.app.domain.model.AcademicRecord
import kotlinx.coroutines.flow.Flow

interface AcademicRepository {
    fun observeRecords(): Flow<List<AcademicRecord>>
    suspend fun getRecordById(id: String): AcademicRecord?
    suspend fun upsertRecord(record: AcademicRecord): Result<Unit>
    suspend fun deleteRecord(id: String): Result<Unit>
}
