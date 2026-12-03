package com.upigo.app.domain.repository

import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import kotlinx.coroutines.flow.Flow

interface AgendaRepository {
    fun observeExams(): Flow<List<Exam>>
    fun observeUpcomingExams(fromEpochDay: Long): Flow<List<Exam>>
    suspend fun getExamById(id: String): Exam?
    suspend fun upsertExam(exam: Exam): Result<Unit>
    suspend fun deleteExam(id: String): Result<Unit>

    fun observeTasks(): Flow<List<StudyTask>>
    fun observePendingTasks(): Flow<List<StudyTask>>
    suspend fun getTaskById(id: String): StudyTask?
    suspend fun upsertTask(task: StudyTask): Result<Unit>
    suspend fun toggleTaskCompleted(id: String, isCompleted: Boolean): Result<Unit>
    suspend fun deleteTask(id: String): Result<Unit>
}
