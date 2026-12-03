package com.upigo.app.data.remote

import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface RemoteAuthResult {
    data class Success(
        val userId: String,
        val email: String,
        val displayName: String
    ) : RemoteAuthResult

    data object CloudUnavailable : RemoteAuthResult
    data class Failure(val message: String, val cause: Throwable? = null) : RemoteAuthResult
}

interface RemoteAuthDataSource {
    val isCloudAvailable: Boolean
    fun currentRemoteUserId(): String?
    fun currentRemoteUserEmail(): String?
    suspend fun signIn(email: String, password: String): RemoteAuthResult
    suspend fun register(fullName: String, email: String, password: String): RemoteAuthResult
    suspend fun signOut()
}

@Singleton
class FirebaseAuthDataSource @Inject constructor(
    private val clientProvider: FirebaseClientProvider
) : RemoteAuthDataSource {

    override val isCloudAvailable: Boolean
        get() = clientProvider.isCloudConfigured

    override fun currentRemoteUserId(): String? =
        clientProvider.getAuthOrNull()?.currentUser?.uid

    override fun currentRemoteUserEmail(): String? =
        clientProvider.getAuthOrNull()?.currentUser?.email

    override suspend fun signIn(email: String, password: String): RemoteAuthResult {
        val auth = clientProvider.getAuthOrNull() ?: return RemoteAuthResult.CloudUnavailable
        return try {
            withContext(Dispatchers.IO) {
                val result = auth.signInWithEmailAndPassword(email, password).await()
                val user = result.user
                    ?: return@withContext RemoteAuthResult.Failure("No se pudo obtener la sesión del usuario")
                RemoteAuthResult.Success(
                    userId = user.uid,
                    email = user.email ?: email,
                    displayName = user.displayName ?: ""
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            RemoteAuthResult.Failure(
                message = e.localizedMessage ?: "Error al iniciar sesión en Firebase",
                cause = e
            )
        }
    }

    override suspend fun register(
        fullName: String,
        email: String,
        password: String
    ): RemoteAuthResult {
        val auth = clientProvider.getAuthOrNull() ?: return RemoteAuthResult.CloudUnavailable
        return try {
            withContext(Dispatchers.IO) {
                val result = auth.createUserWithEmailAndPassword(email, password).await()
                val user = result.user
                    ?: return@withContext RemoteAuthResult.Failure("No se pudo crear la cuenta en Firebase")
                val profileUpdate = userProfileChangeRequest {
                    displayName = fullName
                }
                runCatching { user.updateProfile(profileUpdate).await() }
                RemoteAuthResult.Success(
                    userId = user.uid,
                    email = user.email ?: email,
                    displayName = fullName
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            RemoteAuthResult.Failure(
                message = e.localizedMessage ?: "Error al registrar usuario en Firebase",
                cause = e
            )
        }
    }

    override suspend fun signOut() {
        clientProvider.getAuthOrNull()?.signOut()
    }
}
