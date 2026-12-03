package com.upigo.app.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.upigo.app.data.remote.dto.RemoteAcademicRecordDto
import com.upigo.app.data.remote.dto.RemoteClassScheduleDto
import com.upigo.app.data.remote.dto.RemoteExamDto
import com.upigo.app.data.remote.dto.RemoteStudentProfileDto
import com.upigo.app.data.remote.dto.RemoteTaskDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface RemoteSyncDataSource {
    suspend fun pushProfile(userId: String, dto: RemoteStudentProfileDto)
    suspend fun pullProfilesSince(userId: String, sinceUpdatedAt: Long): List<RemoteStudentProfileDto>

    suspend fun pushSchedule(userId: String, dto: RemoteClassScheduleDto)
    suspend fun pullSchedulesSince(userId: String, sinceUpdatedAt: Long): List<RemoteClassScheduleDto>

    suspend fun pushExam(userId: String, dto: RemoteExamDto)
    suspend fun pullExamsSince(userId: String, sinceUpdatedAt: Long): List<RemoteExamDto>

    suspend fun pushTask(userId: String, dto: RemoteTaskDto)
    suspend fun pullTasksSince(userId: String, sinceUpdatedAt: Long): List<RemoteTaskDto>

    suspend fun pushAcademicRecord(userId: String, dto: RemoteAcademicRecordDto)
    suspend fun pullAcademicRecordsSince(userId: String, sinceUpdatedAt: Long): List<RemoteAcademicRecordDto>
}

@Singleton
class FirestoreSyncDataSource @Inject constructor(
    private val clientProvider: FirebaseClientProvider
) : RemoteSyncDataSource {

    override suspend fun pushProfile(userId: String, dto: RemoteStudentProfileDto) {
        pushDocument(userId, COLLECTION_PROFILES, dto.id, dto.updatedAt, dto.toFirestoreMap())
    }

    override suspend fun pullProfilesSince(
        userId: String,
        sinceUpdatedAt: Long
    ): List<RemoteStudentProfileDto> =
        pullDocumentsSince(userId, COLLECTION_PROFILES, sinceUpdatedAt) { id, data ->
            RemoteStudentProfileDto.fromFirestoreMap(id, data)
        }

    override suspend fun pushSchedule(userId: String, dto: RemoteClassScheduleDto) {
        pushDocument(userId, COLLECTION_SCHEDULES, dto.id, dto.updatedAt, dto.toFirestoreMap())
    }

    override suspend fun pullSchedulesSince(
        userId: String,
        sinceUpdatedAt: Long
    ): List<RemoteClassScheduleDto> =
        pullDocumentsSince(userId, COLLECTION_SCHEDULES, sinceUpdatedAt) { id, data ->
            RemoteClassScheduleDto.fromFirestoreMap(id, data)
        }

    override suspend fun pushExam(userId: String, dto: RemoteExamDto) {
        pushDocument(userId, COLLECTION_EXAMS, dto.id, dto.updatedAt, dto.toFirestoreMap())
    }

    override suspend fun pullExamsSince(
        userId: String,
        sinceUpdatedAt: Long
    ): List<RemoteExamDto> =
        pullDocumentsSince(userId, COLLECTION_EXAMS, sinceUpdatedAt) { id, data ->
            RemoteExamDto.fromFirestoreMap(id, data)
        }

    override suspend fun pushTask(userId: String, dto: RemoteTaskDto) {
        pushDocument(userId, COLLECTION_TASKS, dto.id, dto.updatedAt, dto.toFirestoreMap())
    }

    override suspend fun pullTasksSince(
        userId: String,
        sinceUpdatedAt: Long
    ): List<RemoteTaskDto> =
        pullDocumentsSince(userId, COLLECTION_TASKS, sinceUpdatedAt) { id, data ->
            RemoteTaskDto.fromFirestoreMap(id, data)
        }

    override suspend fun pushAcademicRecord(userId: String, dto: RemoteAcademicRecordDto) {
        pushDocument(userId, COLLECTION_ACADEMIC_RECORDS, dto.id, dto.updatedAt, dto.toFirestoreMap())
    }

    override suspend fun pullAcademicRecordsSince(
        userId: String,
        sinceUpdatedAt: Long
    ): List<RemoteAcademicRecordDto> =
        pullDocumentsSince(userId, COLLECTION_ACADEMIC_RECORDS, sinceUpdatedAt) { id, data ->
            RemoteAcademicRecordDto.fromFirestoreMap(id, data)
        }

    private suspend fun pushDocument(
        userId: String,
        collection: String,
        docId: String,
        localUpdatedAt: Long,
        payload: Map<String, Any?>
    ) {
        val firestore = requireFirestore()
        withContext(Dispatchers.IO) {
            val docRef = firestore
                .collection(COLLECTION_USERS)
                .document(userId)
                .collection(collection)
                .document(docId)

            val existing = docRef.get().await()
            val remoteUpdatedAt = existing.getLong("updatedAt") ?: 0L
            if (existing.exists() && remoteUpdatedAt > localUpdatedAt) {
                return@withContext
            }
            docRef.set(payload, SetOptions.merge()).await()
        }
    }

    private suspend fun <T> pullDocumentsSince(
        userId: String,
        collection: String,
        sinceUpdatedAt: Long,
        mapper: (String, Map<String, Any?>) -> T?
    ): List<T> {
        val firestore = requireFirestore()
        return withContext(Dispatchers.IO) {
            val snapshot = firestore
                .collection(COLLECTION_USERS)
                .document(userId)
                .collection(collection)
                .whereGreaterThan("updatedAt", sinceUpdatedAt)
                .get()
                .await()

            snapshot.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                mapper(doc.id, data)
            }
        }
    }

    private fun requireFirestore(): FirebaseFirestore =
        clientProvider.getFirestoreOrNull()
            ?: throw IllegalStateException("Firebase Firestore no está configurado")

    private companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_PROFILES = "profiles"
        const val COLLECTION_SCHEDULES = "schedules"
        const val COLLECTION_EXAMS = "exams"
        const val COLLECTION_TASKS = "tasks"
        const val COLLECTION_ACADEMIC_RECORDS = "academic_records"
    }
}
