package com.upigo.app.data.repository

import androidx.annotation.VisibleForTesting
import com.upigo.app.data.demo.DemoUserSeeder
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
    private val syncCoordinator: SyncCoordinator,
    private val demoUserSeeder: DemoUserSeeder? = null
) : AuthRepository {

    @VisibleForTesting
    internal constructor(
        remoteAuthDataSource: RemoteAuthDataSource,
        cloudConfigProvider: CloudConfigProvider,
        studentProfileDao: StudentProfileDao,
        userPreferencesDataStore: UserPreferencesDataStore,
        syncCoordinator: SyncCoordinator
    ) : this(
        remoteAuthDataSource = remoteAuthDataSource,
        cloudConfigProvider = cloudConfigProvider,
        studentProfileDao = studentProfileDao,
        userPreferencesDataStore = userPreferencesDataStore,
        syncCoordinator = syncCoordinator,
        demoUserSeeder = null
    )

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
            val account = userPreferencesDataStore.getLocalAccount(normalizedEmail)
            if (account == null) {
                val error = if (!userPreferencesDataStore.hasAnyLocalAccount()) {
                    IllegalStateException(
                        "No hay una cuenta local registrada. Regístrate para usar el modo local."
                    )
                } else {
                    IllegalArgumentException("Correo o contraseña incorrectos")
                }
                return@withContext Result.failure(error)
            }

            val inputHash = sha256(password)
            if (account.passwordHash != inputHash) {
                return@withContext Result.failure(
                    IllegalArgumentException("Correo o contraseña incorrectos")
                )
            }

            val userId = account.userId
            val existingProfile = studentProfileDao.getByUserId(userId)
            if (existingProfile == null) {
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
            } else if (existingProfile.institution.isNotBlank()) {
                userPreferencesDataStore.updateInstitutionName(existingProfile.institution)
            }

            userPreferencesDataStore.saveAuthSession(
                userId = userId,
                email = normalizedEmail,
                isLocalMode = true,
                localPasswordHash = account.passwordHash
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

            if (trimmedName.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("El nombre completo es obligatorio")
                )
            }
            if (trimmedBoleta.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("La boleta o matrícula es obligatoria")
                )
            }
            if (normalizedEmail.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("El correo electrónico es obligatorio")
                )
            }
            if (password.isBlank() || password.length < 6) {
                return@withContext Result.failure(
                    IllegalArgumentException("La contraseña debe tener al menos 6 caracteres")
                )
            }
            if (trimmedCareer.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("La carrera es obligatoria")
                )
            }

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
            if (userPreferencesDataStore.getLocalAccount(normalizedEmail) != null) {
                return@withContext Result.failure(
                    IllegalStateException("Ya existe una cuenta local registrada con este correo")
                )
            }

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
            userPreferencesDataStore.saveLocalAccountSession(
                email = normalizedEmail,
                userId = localUserId,
                passwordHash = passwordHash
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

    override suspend fun loginAsDemoUser(demoUserId: String): Result<AuthSession> {
        val seeder = demoUserSeeder
            ?: return Result.failure(IllegalStateException("DemoUserSeeder no disponible"))
        return seeder.seedAndActivateDemoUser(demoUserId)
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
