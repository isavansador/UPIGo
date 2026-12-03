package com.upigo.app.data.remote

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

interface RemoteMediaDataSource {
    suspend fun uploadImage(
        userId: String,
        category: String,
        itemId: String,
        localFilePath: String
    ): String?
}

@Singleton
class FirebaseStorageMediaDataSource @Inject constructor(
    private val clientProvider: FirebaseClientProvider
) : RemoteMediaDataSource {

    override suspend fun uploadImage(
        userId: String,
        category: String,
        itemId: String,
        localFilePath: String
    ): String? {
        val storage = clientProvider.getStorageOrNull() ?: return null
        val file = File(localFilePath)
        if (!file.exists()) return null

        return withContext(Dispatchers.IO) {
            val ref = storage.reference.child("users/$userId/$category/$itemId.jpg")
            ref.putFile(Uri.fromFile(file)).await()
            ref.downloadUrl.await().toString()
        }
    }
}
