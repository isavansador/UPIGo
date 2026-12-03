package com.upigo.app.domain.repository

import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask

interface ReminderHook {
    suspend fun onExamUpserted(exam: Exam)
    suspend fun onExamDeleted(examId: String)
    suspend fun onTaskUpserted(task: StudyTask)
    suspend fun onTaskDeleted(taskId: String)
}
