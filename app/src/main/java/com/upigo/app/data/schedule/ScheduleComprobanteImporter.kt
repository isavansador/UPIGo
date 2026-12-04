package com.upigo.app.data.schedule

import android.net.Uri
import com.upigo.app.core.hardware.SaesDocumentExtractor
import com.upigo.app.data.local.dao.ClassScheduleDao
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.domain.repository.CredentialRepository
import com.upigo.app.domain.repository.ScheduleRepository
import com.upigo.app.domain.repository.SettingsRepository
import com.upigo.app.domain.usecase.schedule.ParseSaesScheduleUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class ImportComprobanteSummary(
    val importedSessionsCount: Int,
    val distinctSubjectsCount: Int,
    val skippedDuplicatesCount: Int,
    val studentName: String?
)

@Singleton
class ScheduleComprobanteImporter @Inject constructor(
    private val documentExtractor: SaesDocumentExtractor,
    private val parseSaesScheduleUseCase: ParseSaesScheduleUseCase,
    private val scheduleRepository: ScheduleRepository,
    private val classScheduleDao: ClassScheduleDao,
    private val credentialRepository: CredentialRepository,
    private val settingsRepository: SettingsRepository
) {
    suspend fun importFromUri(uri: Uri): Result<ImportComprobanteSummary> =
        withContext(Dispatchers.IO) {
            try {
                val pages = documentExtractor.extractPages(uri).getOrElse { err ->
                    return@withContext Result.failure(err)
                }
                val parsed = parseSaesScheduleUseCase(pages)
                if (parsed.sessions.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            "No se detectaron clases válidas en el comprobante. Asegúrate de seleccionar el PDF o captura del horario."
                        )
                    )
                }

                val now = System.currentTimeMillis()
                // Clean up seeded demo schedules before importing the student's real schedule
                val existingActive = classScheduleDao.observeAllActive().first()
                existingActive
                    .filter { it.id.startsWith(DEMO_ID_PREFIX) }
                    .forEach { demo ->
                        classScheduleDao.softDelete(demo.id, now, SyncStatus.SYNCED)
                    }

                val remainingKeys = existingActive
                    .filterNot { it.id.startsWith(DEMO_ID_PREFIX) }
                    .map { sessionKey(it.subjectName, it.dayOfWeek, it.startMinutes, it.endMinutes) }
                    .toMutableSet()

                var importedCount = 0
                var skippedCount = 0
                val distinctSubjects = mutableSetOf<String>()

                for (session in parsed.sessions) {
                    val key = sessionKey(
                        session.subjectName,
                        session.dayOfWeek,
                        session.startMinutes,
                        session.endMinutes
                    )
                    if (remainingKeys.add(key)) {
                        scheduleRepository.upsertSchedule(
                            ClassSchedule(
                                id = "",
                                subjectName = session.subjectName,
                                dayOfWeek = session.dayOfWeek,
                                startMinutes = session.startMinutes,
                                endMinutes = session.endMinutes,
                                classroom = session.classroom,
                                building = session.building,
                                professor = session.professor,
                                colorHex = session.colorHex
                            )
                        ).getOrThrow()
                        importedCount++
                        distinctSubjects += session.subjectName.uppercase(Locale.ROOT)
                    } else {
                        skippedCount++
                    }
                }

                // Optionally synchronize student identity metadata found on the Comprobante
                val currentCredential = credentialRepository.observeCredential().firstOrNull()
                if (currentCredential != null && (
                        !parsed.studentName.isNullOrBlank() ||
                            !parsed.boleta.isNullOrBlank() ||
                            !parsed.career.isNullOrBlank() ||
                            !parsed.modality.isNullOrBlank()
                        )
                ) {
                    val updatedCredential = currentCredential.copy(
                        fullName = parsed.studentName ?: currentCredential.fullName,
                        boleta = parsed.boleta ?: currentCredential.boleta,
                        career = parsed.career ?: currentCredential.career,
                        modality = parsed.modality ?: currentCredential.modality,
                        institution = "IPN - UPIICSA"
                    )
                    credentialRepository.saveCredential(updatedCredential)
                    settingsRepository.updateInstitutionName("IPN - UPIICSA")
                }

                Result.success(
                    ImportComprobanteSummary(
                        importedSessionsCount = importedCount,
                        distinctSubjectsCount = distinctSubjects.size,
                        skippedDuplicatesCount = skippedCount,
                        studentName = parsed.studentName
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun sessionKey(
        subjectName: String,
        dayOfWeek: Int,
        startMinutes: Int,
        endMinutes: Int
    ): String = "${subjectName.trim().lowercase(Locale.ROOT)}|$dayOfWeek|$startMinutes|$endMinutes"

    companion object {
        private const val DEMO_ID_PREFIX = "demo_"
    }
}
