package com.upigo.app.data.repository

import androidx.annotation.VisibleForTesting
import com.upigo.app.data.local.dao.StudentProfileDao
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.preferences.UserPreferencesDataStore
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.domain.model.StudentCredential
import com.upigo.app.domain.repository.CredentialRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CredentialRepositoryImpl @Inject constructor(
    private val studentProfileDao: StudentProfileDao,
    private val userPreferencesDataStore: UserPreferencesDataStore?,
    private val syncCoordinator: SyncCoordinator
) : CredentialRepository {

    @VisibleForTesting
    internal constructor(
        studentProfileDao: StudentProfileDao,
        syncCoordinator: SyncCoordinator
    ) : this(
        studentProfileDao = studentProfileDao,
        userPreferencesDataStore = null,
        syncCoordinator = syncCoordinator
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeCredential(): Flow<StudentCredential?> =
        userPreferencesDataStore?.authStateFlow
            ?.map { it.isLoggedIn to it.localUserId }
            ?.distinctUntilChanged()
            ?.flatMapLatest { (isLoggedIn, userId) ->
                if (!isLoggedIn || userId.isBlank()) {
                    flowOf(null)
                } else {
                    studentProfileDao.observeByUserId(userId).map { it?.toDomain() }
                }
            }
            ?: studentProfileDao.observeActiveProfile().map { it?.toDomain() }

    override suspend fun saveCredential(credential: StudentCredential): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val activeUserId = credential.userId.ifBlank {
                    userPreferencesDataStore?.getStoredAuthState()?.localUserId.orEmpty()
                }
                val resolvedId = credential.id.ifBlank {
                    if (activeUserId.isNotBlank()) {
                        studentProfileDao.getByUserId(activeUserId)?.id ?: activeUserId
                    } else {
                        UUID.randomUUID().toString()
                    }
                }
                val existing = studentProfileDao.getById(resolvedId)

                val avatarRemoteUrl = if (credential.avatarLocalPath != existing?.avatarLocalPath) {
                    null
                } else {
                    credential.avatarRemoteUrl ?: existing?.avatarRemoteUrl
                }
                val frontRemoteUrl =
                    if (credential.credentialFrontLocalPath != existing?.credentialFrontLocalPath) {
                        null
                    } else {
                        credential.credentialFrontRemoteUrl ?: existing?.credentialFrontRemoteUrl
                    }
                val backRemoteUrl =
                    if (credential.credentialBackLocalPath != existing?.credentialBackLocalPath) {
                        null
                    } else {
                        credential.credentialBackRemoteUrl ?: existing?.credentialBackRemoteUrl
                    }

                val entity = credential.copy(
                    id = resolvedId,
                    userId = activeUserId,
                    avatarRemoteUrl = avatarRemoteUrl,
                    credentialFrontRemoteUrl = frontRemoteUrl,
                    credentialBackRemoteUrl = backRemoteUrl
                ).toEntity(
                    syncStatusOverride = SyncStatus.PENDING,
                    updatedAtOverride = now,
                    isDeleted = false
                )

                studentProfileDao.upsert(entity)
                syncCoordinator.scheduleSync()
                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun updatePhotos(
        id: String,
        avatarLocalPath: String?,
        frontLocalPath: String?,
        backLocalPath: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val existing = studentProfileDao.getById(id)
                ?: userPreferencesDataStore?.getStoredAuthState()?.localUserId
                    ?.takeIf { it.isNotBlank() }
                    ?.let { studentProfileDao.getByUserId(it) }
                ?: return@withContext Result.failure(IllegalStateException("Perfil estudiantil no encontrado"))

            val now = System.currentTimeMillis()
            val updated = existing.copy(
                avatarLocalPath = avatarLocalPath ?: existing.avatarLocalPath,
                avatarRemoteUrl = if (avatarLocalPath != null && avatarLocalPath != existing.avatarLocalPath) {
                    null
                } else {
                    existing.avatarRemoteUrl
                },
                credentialFrontLocalPath = frontLocalPath ?: existing.credentialFrontLocalPath,
                credentialFrontRemoteUrl = if (frontLocalPath != null &&
                    frontLocalPath != existing.credentialFrontLocalPath
                ) {
                    null
                } else {
                    existing.credentialFrontRemoteUrl
                },
                credentialBackLocalPath = backLocalPath ?: existing.credentialBackLocalPath,
                credentialBackRemoteUrl = if (backLocalPath != null &&
                    backLocalPath != existing.credentialBackLocalPath
                ) {
                    null
                } else {
                    existing.credentialBackRemoteUrl
                },
                syncStatus = SyncStatus.PENDING,
                updatedAt = now
            )

            studentProfileDao.upsert(updated)
            syncCoordinator.scheduleSync()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
