package com.upigo.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "student_profiles",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["syncStatus"])
    ]
)
data class StudentProfileEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val fullName: String,
    val boleta: String,
    val email: String,
    val career: String,
    val institution: String = "IPN - UPIICSA",
    val curp: String = "",
    val modality: String = "MODALIDAD ESCOLARIZADA",
    val avatarLocalPath: String? = null,
    val avatarRemoteUrl: String? = null,
    val credentialFrontLocalPath: String? = null,
    val credentialFrontRemoteUrl: String? = null,
    val credentialBackLocalPath: String? = null,
    val credentialBackRemoteUrl: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val updatedAt: Long,
    val isDeleted: Boolean = false
)
