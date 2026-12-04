package com.upigo.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "academic_records",
    indices = [
        Index(value = ["semester"]),
        Index(value = ["syncStatus"])
    ]
)
data class AcademicRecordEntity(
    @PrimaryKey val id: String,
    val subjectName: String,
    val semester: Int,
    val periodLabel: String,
    val grade: Double? = null,
    val credits: Double? = null,
    val isInProgress: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val ownerUserId: String = ""
)
