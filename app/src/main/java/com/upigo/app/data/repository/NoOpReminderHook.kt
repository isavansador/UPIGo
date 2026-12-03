package com.upigo.app.data.repository

import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.repository.ReminderHook
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoOpReminderHook @Inject constructor() : ReminderHook {
    override suspend fun onExamUpserted(exam: Exam) = Unit
    override suspend fun onExamDeleted(examId: String) = Unit
    override suspend fun onTaskUpserted(task: StudyTask) = Unit
    override suspend fun onTaskDeleted(taskId: String) = Unit
}
