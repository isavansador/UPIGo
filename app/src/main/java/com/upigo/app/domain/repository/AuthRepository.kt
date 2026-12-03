package com.upigo.app.domain.repository

import com.upigo.app.domain.model.AuthSession
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val isCloudConfigured: Boolean
    fun observeSession(): Flow<AuthSession>
    suspend fun login(email: String, password: String): Result<AuthSession>
    suspend fun register(
        fullName: String,
        boleta: String,
        email: String,
        password: String,
        career: String,
        institution: String = "IPN - UPIICSA"
    ): Result<AuthSession>
    suspend fun loginAsDemoUser(demoUserId: String): Result<AuthSession> =
        Result.failure(UnsupportedOperationException("Demo no disponible"))
    suspend fun signOut()
}
