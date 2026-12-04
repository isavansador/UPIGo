package com.upigo.app.data.repository

import com.upigo.app.data.local.entity.AcademicRecordEntity
import com.upigo.app.data.local.entity.ClassScheduleEntity
import com.upigo.app.data.local.entity.ExamEntity
import com.upigo.app.data.local.entity.StudentProfileEntity
import com.upigo.app.data.local.entity.TaskEntity
import com.upigo.app.domain.model.AcademicRecord
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudentCredential
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.data.local.entity.SyncStatus as EntitySyncStatus
import com.upigo.app.data.local.entity.TaskPriority as EntityTaskPriority
import com.upigo.app.domain.model.SyncStatus as DomainSyncStatus
import com.upigo.app.domain.model.TaskPriority as DomainTaskPriority

fun EntitySyncStatus.toDomain(): DomainSyncStatus = when (this) {
    EntitySyncStatus.PENDING -> DomainSyncStatus.PENDING
    EntitySyncStatus.SYNCED -> DomainSyncStatus.SYNCED
    EntitySyncStatus.ERROR -> DomainSyncStatus.ERROR
}

fun DomainSyncStatus.toEntity(): EntitySyncStatus = when (this) {
    DomainSyncStatus.PENDING -> EntitySyncStatus.PENDING
    DomainSyncStatus.SYNCED -> EntitySyncStatus.SYNCED
    DomainSyncStatus.ERROR -> EntitySyncStatus.ERROR
}

fun EntityTaskPriority.toDomain(): DomainTaskPriority = when (this) {
    EntityTaskPriority.LOW -> DomainTaskPriority.LOW
    EntityTaskPriority.MEDIUM -> DomainTaskPriority.MEDIUM
    EntityTaskPriority.HIGH -> DomainTaskPriority.HIGH
}

fun DomainTaskPriority.toEntity(): EntityTaskPriority = when (this) {
    DomainTaskPriority.LOW -> EntityTaskPriority.LOW
    DomainTaskPriority.MEDIUM -> EntityTaskPriority.MEDIUM
    DomainTaskPriority.HIGH -> EntityTaskPriority.HIGH
}

fun StudentProfileEntity.toDomain(): StudentCredential = StudentCredential(
    id = id,
    userId = userId,
    fullName = fullName,
    boleta = boleta,
    email = email,
    career = career,
    institution = institution,
    curp = curp,
    modality = modality,
    avatarLocalPath = avatarLocalPath,
    avatarRemoteUrl = avatarRemoteUrl,
    credentialFrontLocalPath = credentialFrontLocalPath,
    credentialFrontRemoteUrl = credentialFrontRemoteUrl,
    credentialBackLocalPath = credentialBackLocalPath,
    credentialBackRemoteUrl = credentialBackRemoteUrl,
    syncStatus = syncStatus.toDomain(),
    updatedAt = updatedAt
)

fun StudentCredential.toEntity(
    syncStatusOverride: EntitySyncStatus = syncStatus.toEntity(),
    updatedAtOverride: Long = updatedAt,
    isDeleted: Boolean = false
): StudentProfileEntity = StudentProfileEntity(
    id = id,
    userId = userId,
    fullName = fullName,
    boleta = boleta,
    email = email,
    career = career,
    institution = institution,
    curp = curp,
    modality = modality,
    avatarLocalPath = avatarLocalPath,
    avatarRemoteUrl = avatarRemoteUrl,
    credentialFrontLocalPath = credentialFrontLocalPath,
    credentialFrontRemoteUrl = credentialFrontRemoteUrl,
    credentialBackLocalPath = credentialBackLocalPath,
    credentialBackRemoteUrl = credentialBackRemoteUrl,
    syncStatus = syncStatusOverride,
    updatedAt = updatedAtOverride,
    isDeleted = isDeleted
)

fun ClassScheduleEntity.toDomain(): ClassSchedule = ClassSchedule(
    id = id,
    subjectName = subjectName,
    dayOfWeek = dayOfWeek,
    startMinutes = startMinutes,
    endMinutes = endMinutes,
    classroom = classroom,
    building = building,
    professor = professor,
    colorHex = colorHex,
    syncStatus = syncStatus.toDomain(),
    updatedAt = updatedAt
)

fun ClassSchedule.toEntity(
    syncStatusOverride: EntitySyncStatus = syncStatus.toEntity(),
    updatedAtOverride: Long = updatedAt,
    isDeleted: Boolean = false,
    ownerUserId: String = ""
): ClassScheduleEntity = ClassScheduleEntity(
    id = id,
    subjectName = subjectName,
    dayOfWeek = dayOfWeek,
    startMinutes = startMinutes,
    endMinutes = endMinutes,
    classroom = classroom,
    building = building,
    professor = professor,
    colorHex = colorHex,
    syncStatus = syncStatusOverride,
    updatedAt = updatedAtOverride,
    isDeleted = isDeleted,
    ownerUserId = ownerUserId
)

fun ExamEntity.toDomain(): Exam = Exam(
    id = id,
    subjectName = subjectName,
    scheduleId = scheduleId,
    examDateEpochDay = examDateEpochDay,
    examTimeMinutes = examTimeMinutes,
    classroom = classroom,
    topics = topics,
    reminderScheduledAt = reminderScheduledAt,
    syncStatus = syncStatus.toDomain(),
    updatedAt = updatedAt
)

fun Exam.toEntity(
    syncStatusOverride: EntitySyncStatus = syncStatus.toEntity(),
    updatedAtOverride: Long = updatedAt,
    isDeleted: Boolean = false,
    ownerUserId: String = ""
): ExamEntity = ExamEntity(
    id = id,
    subjectName = subjectName,
    scheduleId = scheduleId,
    examDateEpochDay = examDateEpochDay,
    examTimeMinutes = examTimeMinutes,
    classroom = classroom,
    topics = topics,
    reminderScheduledAt = reminderScheduledAt,
    syncStatus = syncStatusOverride,
    updatedAt = updatedAtOverride,
    isDeleted = isDeleted,
    ownerUserId = ownerUserId
)

fun TaskEntity.toDomain(): StudyTask = StudyTask(
    id = id,
    title = title,
    description = description,
    subjectName = subjectName,
    scheduleId = scheduleId,
    dueDateEpochDay = dueDateEpochDay,
    dueTimeMinutes = dueTimeMinutes,
    priority = priority.toDomain(),
    isCompleted = isCompleted,
    notePhotoLocalPath = notePhotoLocalPath,
    notePhotoRemoteUrl = notePhotoRemoteUrl,
    reminderScheduledAt = reminderScheduledAt,
    syncStatus = syncStatus.toDomain(),
    updatedAt = updatedAt
)

fun StudyTask.toEntity(
    syncStatusOverride: EntitySyncStatus = syncStatus.toEntity(),
    updatedAtOverride: Long = updatedAt,
    isDeleted: Boolean = false,
    ownerUserId: String = ""
): TaskEntity = TaskEntity(
    id = id,
    title = title,
    description = description,
    subjectName = subjectName,
    scheduleId = scheduleId,
    dueDateEpochDay = dueDateEpochDay,
    dueTimeMinutes = dueTimeMinutes,
    priority = priority.toEntity(),
    isCompleted = isCompleted,
    notePhotoLocalPath = notePhotoLocalPath,
    notePhotoRemoteUrl = notePhotoRemoteUrl,
    reminderScheduledAt = reminderScheduledAt,
    syncStatus = syncStatusOverride,
    updatedAt = updatedAtOverride,
    isDeleted = isDeleted,
    ownerUserId = ownerUserId
)

fun AcademicRecordEntity.toDomain(): AcademicRecord = AcademicRecord(
    id = id,
    subjectName = subjectName,
    semester = semester,
    periodLabel = periodLabel,
    grade = grade,
    credits = credits,
    isInProgress = isInProgress,
    syncStatus = syncStatus.toDomain(),
    updatedAt = updatedAt
)

fun AcademicRecord.toEntity(
    syncStatusOverride: EntitySyncStatus = syncStatus.toEntity(),
    updatedAtOverride: Long = updatedAt,
    isDeleted: Boolean = false,
    ownerUserId: String = ""
): AcademicRecordEntity = AcademicRecordEntity(
    id = id,
    subjectName = subjectName,
    semester = semester,
    periodLabel = periodLabel,
    grade = grade,
    credits = credits,
    isInProgress = isInProgress,
    syncStatus = syncStatusOverride,
    updatedAt = updatedAtOverride,
    isDeleted = isDeleted,
    ownerUserId = ownerUserId
)
