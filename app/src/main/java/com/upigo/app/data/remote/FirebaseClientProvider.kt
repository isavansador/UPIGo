package com.upigo.app.data.remote

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface CloudConfigProvider {
    val isCloudConfigured: Boolean
}

@Singleton
class FirebaseClientProvider @Inject constructor(
    @param:ApplicationContext private val context: Context
) : CloudConfigProvider {

    override val isCloudConfigured: Boolean
        get() = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    private fun defaultAppOrNull(): FirebaseApp? {
        if (!isCloudConfigured) return null
        return runCatching { FirebaseApp.getInstance() }.getOrNull()
    }

    fun getAuthOrNull(): FirebaseAuth? =
        defaultAppOrNull()?.let { app -> runCatching { FirebaseAuth.getInstance(app) }.getOrNull() }

    fun getFirestoreOrNull(): FirebaseFirestore? =
        defaultAppOrNull()?.let { app -> runCatching { FirebaseFirestore.getInstance(app) }.getOrNull() }

    fun getStorageOrNull(): FirebaseStorage? =
        defaultAppOrNull()?.let { app -> runCatching { FirebaseStorage.getInstance(app) }.getOrNull() }
}
