package com.upigo.app.domain.repository

import com.upigo.app.domain.model.StudentCredential
import kotlinx.coroutines.flow.Flow

interface CredentialRepository {
    fun observeCredential(): Flow<StudentCredential?>
    suspend fun saveCredential(credential: StudentCredential): Result<Unit>
    suspend fun updatePhotos(
        id: String,
        avatarLocalPath: String? = null,
        frontLocalPath: String? = null,
        backLocalPath: String? = null
    ): Result<Unit>
}
