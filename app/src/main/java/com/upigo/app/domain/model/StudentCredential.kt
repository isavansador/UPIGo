package com.upigo.app.domain.model

data class StudentCredential(
    val id: String,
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
    val updatedAt: Long = 0L
)
