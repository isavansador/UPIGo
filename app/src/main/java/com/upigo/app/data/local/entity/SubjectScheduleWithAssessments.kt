package com.upigo.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

data class SubjectScheduleWithAssessments(
    @Embedded
    val schedule: ClassScheduleEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "scheduleId"
    )
    val exams: List<ExamEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "scheduleId"
    )
    val tasks: List<TaskEntity>
)
