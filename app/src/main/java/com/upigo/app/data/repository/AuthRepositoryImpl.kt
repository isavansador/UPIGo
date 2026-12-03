package com.upigo.app.data.repository

import com.upigo.app.data.local.dao.StudentProfileDao
import com.upigo.app.data.local.entity.StudentProfileEntity
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.preferences.UserPreferencesDataStore
import com.upigo.app.data.remote.CloudConfigProvider
import com.upigo.app.data.remote.RemoteAuthDataSource
import com.upigo.app.data.remote.RemoteAuthResult
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.domain.model.AuthSession
import com.upigo.app.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val remoteAuthDataSource: RemoteAuthDataSource,
    private val cloudConfigProvider: CloudConfigProvider,
    private val studentProfileDao: StudentProfileDao,
    private val userPreferencesDataStore: UserPreferencesDataStore,
    private val syncCoordinator: SyncCoordinator
) : AuthRepository {

    override val isCloudConfigured: Boolean
        get() = cloudConfigProvider.isCloudConfigured

    override fun observeSession(): Flow<AuthSession> =
        userPreferencesDataStore.authStateFlow.map { stored ->
            AuthSession(
                isLoggedIn = stored.isLoggedIn,
                userId = stored.localUserId,
                email = stored.localUserEmail,
                isLocalMode = stored.isLocalMode,
                isCloudConfigured = cloudConfigProvider.isCloudConfigured
            )
        }

    override suspend fun login(email: String, password: String): Result<AuthSession> =
        withContext(Dispatchers.IO) {
            val normalizedEmail = email.trim().lowercase()
            if (normalizedEmail.isEmpty() || password.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Ingresa correo electrónico y contraseña")
                )
            }

            if (cloudConfigProvider.isCloudConfigured) {
                when (val remoteResult = remoteAuthDataSource.signIn(normalizedEmail, password)) {
                    is RemoteAuthResult.Success -> {
                        val now = System.currentTimeMillis()
                        val existing = studentProfileDao.getByUserId(remoteResult.userId)
                        if (existing == null) {
                            studentProfileDao.upsert(
                                StudentProfileEntity(
                                    id = remoteResult.userId,
                                    userId = remoteResult.userId,
                                    fullName = remoteResult.displayName.ifBlank {
                                        remoteResult.email.substringBefore('@')
                                    },
                                    boleta = "",
                                    email = remoteResult.email,
                                    career = "",
                                    institution = UserPreferencesDataStore.DEFAULT_INSTITUTION,
                                    syncStatus = SyncStatus.PENDING,
                                    updatedAt = now,
                                    isDeleted = false
                                )
                            )
                        }
                        userPreferencesDataStore.saveAuthSession(
                            userId = remoteResult.userId,
                            email = remoteResult.email,
                            isLocalMode = false
                        )
                        syncCoordinator.scheduleSync()
                        return@withContext Result.success(
                            AuthSession(
                                isLoggedIn = true,
                                userId = remoteResult.userId,
                                email = remoteResult.email,
                                isLocalMode = false,
                                isCloudConfigured = true
                            )
                        )
                    }

                    is RemoteAuthResult.Failure -> {
                        return@withContext Result.failure(
                            IllegalStateException(remoteResult.message, remoteResult.cause)
                        )
                    }

                    RemoteAuthResult.CloudUnavailable -> {
                        // Fall back cleanly to Local Mode
                    }
                }
            }

            // Safe Local Mode authentication
            val stored = userPreferencesDataStore.getStoredAuthState()
            if (stored.localUserEmail.isBlank() || stored.localPasswordHash.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "No hay una cuenta local registrada. Regístrate para usar el modo local."
                    )
                )
            }

            val inputHash = sha256(password)
            if (!stored.localUserEmail.equals(normalizedEmail, ignoreCase = true) ||
                stored.localPasswordHash != inputHash
            ) {
                return@withContext Result.failure(
                    IllegalArgumentException("Correo o contraseña incorrectos")
                )
            }

            val userId = stored.localUserId.ifBlank { "local-${UUID.randomUUID()}" }
            if (studentProfileDao.getByUserId(userId) == null) {
                studentProfileDao.upsert(
                    StudentProfileEntity(
                        id = userId,
                        userId = userId,
                        fullName = normalizedEmail.substringBefore('@'),
                        boleta = "",
                        email = normalizedEmail,
                        career = "",
                        institution = UserPreferencesDataStore.DEFAULT_INSTITUTION,
                        syncStatus = SyncStatus.PENDING,
                        updatedAt = System.currentTimeMillis(),
                        isDeleted = false
                    )
                )
            }

            userPreferencesDataStore.saveAuthSession(
                userId = userId,
                email = normalizedEmail,
                isLocalMode = true
            )

            Result.success(
                AuthSession(
                    isLoggedIn = true,
                    userId = userId,
                    email = normalizedEmail,
                    isLocalMode = true,
                    isCloudConfigured = cloudConfigProvider.isCloudConfigured
                )
            )
        }

    override suspend fun register(
        fullName: String,
        boleta: String,
        email: String,
        password: String,
        career: String,
        institution: String
    ): Result<AuthSession> = withContext(Dispatchers.IO) {
        try {
            val normalizedEmail = email.trim().lowercase()
            val trimmedName = fullName.trim()
            val trimmedBoleta = boleta.trim()
            val trimmedCareer = career.trim()
            val trimmedInstitution = institution.trim()
                .ifEmpty { UserPreferencesDataStore.DEFAULT_INSTITUTION }
            val now = System.currentTimeMillis()

            if (cloudConfigProvider.isCloudConfigured) {
                when (val remoteResult = remoteAuthDataSource.register(
                    fullName = trimmedName,
                    email = normalizedEmail,
                    password = password
                )) {
                    is RemoteAuthResult.Success -> {
                        val profile = StudentProfileEntity(
                            id = remoteResult.userId,
                            userId = remoteResult.userId,
                            fullName = trimmedName,
                            boleta = trimmedBoleta,
                            email = remoteResult.email,
                            career = trimmedCareer,
                            institution = trimmedInstitution,
                            syncStatus = SyncStatus.PENDING,
                            updatedAt = now,
                            isDeleted = false
                        )
                        studentProfileDao.upsert(profile)
                        userPreferencesDataStore.updateInstitutionName(trimmedInstitution)
                        userPreferencesDataStore.saveAuthSession(
                            userId = remoteResult.userId,
                            email = remoteResult.email,
                            isLocalMode = false
                        )
                        syncCoordinator.scheduleSync()
                        return@withContext Result.success(
                            AuthSession(
                                isLoggedIn = true,
                                userId = remoteResult.userId,
                                email = remoteResult.email,
                                isLocalMode = false,
                                isCloudConfigured = true
                            )
                        )
                    }

                    is RemoteAuthResult.Failure -> {
                        return@withContext Result.failure(
                            IllegalStateException(remoteResult.message, remoteResult.cause)
                        )
                    }

                    RemoteAuthResult.CloudUnavailable -> {
                        // Fall through to Local Mode registration
                    }
                }
            }

            // Local Mode registration
            val localUserId = "local-${UUID.randomUUID()}"
            val passwordHash = sha256(password)
            val profile = StudentProfileEntity(
                id = localUserId,
                userId = localUserId,
                fullName = trimmedName,
                boleta = trimmedBoleta,
                email = normalizedEmail,
                career = trimmedCareer,
                institution = trimmedInstitution,
                syncStatus = SyncStatus.PENDING,
                updatedAt = now,
                isDeleted = false
            )
            studentProfileDao.upsert(profile)
            userPreferencesDataStore.updateInstitutionName(trimmedInstitution)
            userPreferencesDataStore.saveAuthSession(
                userId = localUserId,
                email = normalizedEmail,
                isLocalMode = true,
                localPasswordHash = passwordHash
            )

            Result.success(
                AuthSession(
                    isLoggedIn = true,
                    userId = localUserId,
                    email = normalizedEmail,
                    isLocalMode = true,
                    isCloudConfigured = cloudConfigProvider.isCloudConfigured
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signOut() {
        withContext(Dispatchers.IO) {
            runCatching { remoteAuthDataSource.signOut() }
            userPreferencesDataStore.clearLoginSession()
        }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }
}
