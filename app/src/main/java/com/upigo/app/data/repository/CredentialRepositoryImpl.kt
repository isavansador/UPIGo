package com.upigo.app.data.repository

import com.upigo.app.data.local.dao.StudentProfileDao
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.sync.SyncCoordinator
import com.upigo.app.domain.model.StudentCredential
import com.upigo.app.domain.repository.CredentialRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CredentialRepositoryImpl @Inject constructor(
    private val studentProfileDao: StudentProfileDao,
    private val syncCoordinator: SyncCoordinator
) : CredentialRepository {

    override fun observeCredential(): Flow<StudentCredential?> =
        studentProfileDao.observeActiveProfile().map { it?.toDomain() }

    override suspend fun saveCredential(credential: StudentCredential): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val resolvedId = credential.id.ifBlank { UUID.randomUUID().toString() }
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
