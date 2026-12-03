package com.upigo.app.data.remote.dto

import com.upigo.app.data.local.entity.TaskPriority

data class RemoteStudentProfileDto(
    val id: String,
    val userId: String,
    val fullName: String,
    val boleta: String,
    val email: String,
    val career: String,
    val institution: String,
    val curp: String = "",
    val modality: String = "MODALIDAD ESCOLARIZADA",
    val avatarRemoteUrl: String? = null,
    val credentialFrontRemoteUrl: String? = null,
    val credentialBackRemoteUrl: String? = null,
    val updatedAt: Long,
    val isDeleted: Boolean = false
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "userId" to userId,
        "fullName" to fullName,
        "boleta" to boleta,
        "email" to email,
        "career" to career,
        "institution" to institution,
        "curp" to curp,
        "modality" to modality,
        "avatarRemoteUrl" to avatarRemoteUrl,
        "credentialFrontRemoteUrl" to credentialFrontRemoteUrl,
        "credentialBackRemoteUrl" to credentialBackRemoteUrl,
        "updatedAt" to updatedAt,
        "isDeleted" to isDeleted
    )

    companion object {
        fun fromFirestoreMap(docId: String, data: Map<String, Any?>): RemoteStudentProfileDto? {
            val updatedAt = data.longOrNull("updatedAt") ?: return null
            return RemoteStudentProfileDto(
                id = data.stringOrNull("id") ?: docId,
                userId = data.stringOrNull("userId") ?: "",
                fullName = data.stringOrNull("fullName") ?: "",
                boleta = data.stringOrNull("boleta") ?: "",
                email = data.stringOrNull("email") ?: "",
                career = data.stringOrNull("career") ?: "",
                institution = data.stringOrNull("institution") ?: "IPN - UPIICSA",
                curp = data.stringOrNull("curp") ?: "",
                modality = data.stringOrNull("modality") ?: "MODALIDAD ESCOLARIZADA",
                avatarRemoteUrl = data.stringOrNull("avatarRemoteUrl"),
                credentialFrontRemoteUrl = data.stringOrNull("credentialFrontRemoteUrl"),
                credentialBackRemoteUrl = data.stringOrNull("credentialBackRemoteUrl"),
                updatedAt = updatedAt,
                isDeleted = data.boolOrDefault("isDeleted")
            )
        }
    }
}

data class RemoteClassScheduleDto(
    val id: String,
    val subjectName: String,
    val dayOfWeek: Int,
    val startMinutes: Int,
    val endMinutes: Int,
    val classroom: String,
    val building: String,
    val professor: String,
    val colorHex: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "subjectName" to subjectName,
        "dayOfWeek" to dayOfWeek,
        "startMinutes" to startMinutes,
        "endMinutes" to endMinutes,
        "classroom" to classroom,
        "building" to building,
        "professor" to professor,
        "colorHex" to colorHex,
        "updatedAt" to updatedAt,
        "isDeleted" to isDeleted
    )

    companion object {
        fun fromFirestoreMap(docId: String, data: Map<String, Any?>): RemoteClassScheduleDto? {
            val updatedAt = data.longOrNull("updatedAt") ?: return null
            return RemoteClassScheduleDto(
                id = data.stringOrNull("id") ?: docId,
                subjectName = data.stringOrNull("subjectName") ?: "",
                dayOfWeek = data.intOrNull("dayOfWeek") ?: 1,
                startMinutes = data.intOrNull("startMinutes") ?: 0,
                endMinutes = data.intOrNull("endMinutes") ?: 60,
                classroom = data.stringOrNull("classroom") ?: "",
                building = data.stringOrNull("building") ?: "",
                professor = data.stringOrNull("professor") ?: "",
                colorHex = data.longOrNull("colorHex") ?: 0xFF6C1D45L,
                updatedAt = updatedAt,
                isDeleted = data.boolOrDefault("isDeleted")
            )
        }
    }
}

data class RemoteExamDto(
    val id: String,
    val subjectName: String,
    val scheduleId: String? = null,
    val examDateEpochDay: Long,
    val examTimeMinutes: Int,
    val classroom: String,
    val topics: String,
    val reminderScheduledAt: Long? = null,
    val updatedAt: Long,
    val isDeleted: Boolean = false
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "subjectName" to subjectName,
        "scheduleId" to scheduleId,
        "examDateEpochDay" to examDateEpochDay,
        "examTimeMinutes" to examTimeMinutes,
        "classroom" to classroom,
        "topics" to topics,
        "reminderScheduledAt" to reminderScheduledAt,
        "updatedAt" to updatedAt,
        "isDeleted" to isDeleted
    )

    companion object {
        fun fromFirestoreMap(docId: String, data: Map<String, Any?>): RemoteExamDto? {
            val updatedAt = data.longOrNull("updatedAt") ?: return null
            return RemoteExamDto(
                id = data.stringOrNull("id") ?: docId,
                subjectName = data.stringOrNull("subjectName") ?: "",
                scheduleId = data.stringOrNull("scheduleId"),
                examDateEpochDay = data.longOrNull("examDateEpochDay") ?: 0L,
                examTimeMinutes = data.intOrNull("examTimeMinutes") ?: 0,
                classroom = data.stringOrNull("classroom") ?: "",
                topics = data.stringOrNull("topics") ?: "",
                reminderScheduledAt = data.longOrNull("reminderScheduledAt"),
                updatedAt = updatedAt,
                isDeleted = data.boolOrDefault("isDeleted")
            )
        }
    }
}

data class RemoteTaskDto(
    val id: String,
    val title: String,
    val description: String,
    val subjectName: String,
    val scheduleId: String? = null,
    val dueDateEpochDay: Long,
    val dueTimeMinutes: Int,
    val priority: String = TaskPriority.MEDIUM.name,
    val isCompleted: Boolean = false,
    val notePhotoRemoteUrl: String? = null,
    val reminderScheduledAt: Long? = null,
    val updatedAt: Long,
    val isDeleted: Boolean = false
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "title" to title,
        "description" to description,
        "subjectName" to subjectName,
        "scheduleId" to scheduleId,
        "dueDateEpochDay" to dueDateEpochDay,
        "dueTimeMinutes" to dueTimeMinutes,
        "priority" to priority,
        "isCompleted" to isCompleted,
        "notePhotoRemoteUrl" to notePhotoRemoteUrl,
        "reminderScheduledAt" to reminderScheduledAt,
        "updatedAt" to updatedAt,
        "isDeleted" to isDeleted
    )

    companion object {
        fun fromFirestoreMap(docId: String, data: Map<String, Any?>): RemoteTaskDto? {
            val updatedAt = data.longOrNull("updatedAt") ?: return null
            return RemoteTaskDto(
                id = data.stringOrNull("id") ?: docId,
                title = data.stringOrNull("title") ?: "",
                description = data.stringOrNull("description") ?: "",
                subjectName = data.stringOrNull("subjectName") ?: "",
                scheduleId = data.stringOrNull("scheduleId"),
                dueDateEpochDay = data.longOrNull("dueDateEpochDay") ?: 0L,
                dueTimeMinutes = data.intOrNull("dueTimeMinutes") ?: 0,
                priority = data.stringOrNull("priority") ?: TaskPriority.MEDIUM.name,
                isCompleted = data.boolOrDefault("isCompleted"),
                notePhotoRemoteUrl = data.stringOrNull("notePhotoRemoteUrl"),
                reminderScheduledAt = data.longOrNull("reminderScheduledAt"),
                updatedAt = updatedAt,
                isDeleted = data.boolOrDefault("isDeleted")
            )
        }
    }
}

data class RemoteAcademicRecordDto(
    val id: String,
    val subjectName: String,
    val semester: Int,
    val periodLabel: String,
    val grade: Double? = null,
    val credits: Double? = null,
    val isInProgress: Boolean = false,
    val updatedAt: Long,
    val isDeleted: Boolean = false
) {
    fun toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "subjectName" to subjectName,
        "semester" to semester,
        "periodLabel" to periodLabel,
        "grade" to grade,
        "credits" to credits,
        "isInProgress" to isInProgress,
        "updatedAt" to updatedAt,
        "isDeleted" to isDeleted
    )

    companion object {
        fun fromFirestoreMap(docId: String, data: Map<String, Any?>): RemoteAcademicRecordDto? {
            val updatedAt = data.longOrNull("updatedAt") ?: return null
            return RemoteAcademicRecordDto(
                id = data.stringOrNull("id") ?: docId,
                subjectName = data.stringOrNull("subjectName") ?: "",
                semester = data.intOrNull("semester") ?: 1,
                periodLabel = data.stringOrNull("periodLabel") ?: "",
                grade = data.doubleOrNull("grade"),
                credits = data.doubleOrNull("credits"),
                isInProgress = data.boolOrDefault("isInProgress"),
                updatedAt = updatedAt,
                isDeleted = data.boolOrDefault("isDeleted")
            )
        }
    }
}

private fun Map<String, Any?>.stringOrNull(key: String): String? = this[key] as? String
private fun Map<String, Any?>.longOrNull(key: String): Long? = (this[key] as? Number)?.toLong()
private fun Map<String, Any?>.intOrNull(key: String): Int? = (this[key] as? Number)?.toInt()
private fun Map<String, Any?>.doubleOrNull(key: String): Double? = (this[key] as? Number)?.toDouble()
private fun Map<String, Any?>.boolOrDefault(key: String, default: Boolean = false): Boolean =
    (this[key] as? Boolean) ?: default
