package com.upigo.app.data.demo

import android.content.Context
import com.upigo.app.data.local.dao.AcademicRecordDao
import com.upigo.app.data.local.dao.ClassScheduleDao
import com.upigo.app.data.local.dao.ExamDao
import com.upigo.app.data.local.dao.StudentProfileDao
import com.upigo.app.data.local.dao.TaskDao
import com.upigo.app.data.local.entity.AcademicRecordEntity
import com.upigo.app.data.local.entity.ClassScheduleEntity
import com.upigo.app.data.local.entity.ExamEntity
import com.upigo.app.data.local.entity.StudentProfileEntity
import com.upigo.app.data.local.entity.SyncStatus
import com.upigo.app.data.local.entity.TaskEntity
import com.upigo.app.data.local.entity.TaskPriority
import com.upigo.app.data.local.preferences.UserPreferencesDataStore
import com.upigo.app.data.remote.CloudConfigProvider
import com.upigo.app.domain.model.AuthSession
import com.upigo.app.domain.model.DemoStudentSpec
import com.upigo.app.domain.model.UpigoDemoStudents
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DemoUserSeeder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val studentProfileDao: StudentProfileDao,
    private val classScheduleDao: ClassScheduleDao,
    private val examDao: ExamDao,
    private val taskDao: TaskDao,
    private val academicRecordDao: AcademicRecordDao,
    private val userPreferencesDataStore: UserPreferencesDataStore,
    private val cloudConfigProvider: CloudConfigProvider
) {
    suspend fun seedAndActivateDemoUser(demoId: String): Result<AuthSession> =
        withContext(Dispatchers.IO) {
            try {
                val spec = UpigoDemoStudents.findById(demoId)
                    ?: return@withContext Result.failure(
                        IllegalArgumentException("Usuario de prueba no encontrado")
                    )

                val now = System.currentTimeMillis()
                val avatarPath = ensureDemoAvatarFile(spec)

                val existingProfile = studentProfileDao.getByUserId(spec.id)
                    ?: studentProfileDao.getById(spec.id)

                val profileEntity = StudentProfileEntity(
                    id = existingProfile?.id ?: spec.id,
                    userId = spec.id,
                    fullName = existingProfile?.fullName?.takeIf { it.isNotBlank() } ?: spec.fullName,
                    boleta = existingProfile?.boleta?.takeIf { it.isNotBlank() } ?: spec.boleta,
                    email = spec.email,
                    career = existingProfile?.career?.takeIf { it.isNotBlank() } ?: spec.career,
                    institution = existingProfile?.institution?.takeIf { it.isNotBlank() } ?: spec.institution,
                    curp = existingProfile?.curp?.takeIf { it.isNotBlank() } ?: spec.curp,
                    modality = existingProfile?.modality?.takeIf { it.isNotBlank() } ?: spec.modality,
                    avatarLocalPath = existingProfile?.avatarLocalPath?.takeIf { File(it).exists() } ?: avatarPath,
                    avatarRemoteUrl = existingProfile?.avatarRemoteUrl,
                    credentialFrontLocalPath = existingProfile?.credentialFrontLocalPath,
                    credentialFrontRemoteUrl = existingProfile?.credentialFrontRemoteUrl,
                    credentialBackLocalPath = existingProfile?.credentialBackLocalPath,
                    credentialBackRemoteUrl = existingProfile?.credentialBackRemoteUrl,
                    syncStatus = SyncStatus.SYNCED,
                    updatedAt = now,
                    isDeleted = false
                )
                studentProfileDao.upsert(profileEntity)

                clearPreviousDemoAcademicData(now)
                seedSchedulesFor(spec, now)
                seedExamsFor(spec, now)
                seedTasksFor(spec, now)
                seedAcademicRecordsFor(spec, now)

                userPreferencesDataStore.updateInstitutionName(spec.institution)
                val demoHash = sha256("demo-upigo-${spec.id}")
                userPreferencesDataStore.saveLocalAccountSession(
                    email = spec.email,
                    userId = spec.id,
                    passwordHash = demoHash
                )

                Result.success(
                    AuthSession(
                        isLoggedIn = true,
                        userId = spec.id,
                        email = spec.email,
                        isLocalMode = true,
                        isCloudConfigured = cloudConfigProvider.isCloudConfigured
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun ensureDemoAvatarFile(spec: DemoStudentSpec): String? {
        val dir = File(context.filesDir, "demo_avatars").apply {
            if (!exists()) mkdirs()
        }
        val destFile = File(dir, "${spec.id}.jpg")
        if (destFile.exists() && destFile.length() > 0L) {
            return destFile.absolutePath
        }
        val resId = context.resources.getIdentifier(
            spec.avatarDrawableName,
            "drawable",
            context.packageName
        )
        if (resId == 0) return null
        return runCatching {
            context.resources.openRawResource(resId).use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            destFile.absolutePath
        }.getOrNull()
    }

    private suspend fun clearPreviousDemoAcademicData(now: Long) {
        classScheduleDao.observeAllActive().first()
            .filter { it.id.startsWith(DEMO_ID_PREFIX) }
            .forEach { classScheduleDao.softDelete(it.id, now, SyncStatus.SYNCED) }
        examDao.observeAllActive().first()
            .filter { it.id.startsWith(DEMO_ID_PREFIX) }
            .forEach { examDao.softDelete(it.id, now, SyncStatus.SYNCED) }
        taskDao.observeAllActive().first()
            .filter { it.id.startsWith(DEMO_ID_PREFIX) }
            .forEach { taskDao.softDelete(it.id, now, SyncStatus.SYNCED) }
        academicRecordDao.observeAllActive().first()
            .filter { it.id.startsWith(DEMO_ID_PREFIX) }
            .forEach { academicRecordDao.softDelete(it.id, now, SyncStatus.SYNCED) }
    }

    private suspend fun seedSchedulesFor(spec: DemoStudentSpec, now: Long) {
        val templates = when (spec.id) {
            "demo_ciencias" -> listOf(
                ScheduleTemplate("Ing. de Software", 1, 8 * 60, 10 * 60, "204", "Edif. de Ingeniería", "M. en C. Laura Méndez", 0xFF6C1D45, SyncStatus.SYNCED),
                ScheduleTemplate("Bases de Datos Distribuidas", 2, 10 * 60, 12 * 60, "Lab. BD-2", "Edif. de Cómputo", "Dr. Carlos Herrera", 0xFF1E7A5C, SyncStatus.SYNCED),
                ScheduleTemplate("Seguridad Informática", 3, 9 * 60, 11 * 60, "302", "Edif. Cultural", "Ing. Sofía Domínguez", 0xFF1565C0, SyncStatus.PENDING),
                ScheduleTemplate("Redes y Conectividad", 4, 11 * 60, 13 * 60, "Lab. Redes", "Edif. de Ingeniería", "Ing. Roberto Salgado", 0xFFB26A00, SyncStatus.SYNCED),
                ScheduleTemplate("Inteligencia Artificial", 5, 8 * 60, 10 * 60, "401", "Edif. de Graduados", "Dra. Elena Navarro", 0xFF6A1B9A, SyncStatus.SYNCED),
                ScheduleTemplate("Taller de Titulación", 6, 9 * 60, 11 * 60, "108", "Edif. de Básicas", "M. en A. Héctor Ruiz", 0xFF00838F, SyncStatus.SYNCED)
            )
            "demo_industrial" -> listOf(
                ScheduleTemplate("Investigación de Operaciones", 1, 7 * 60, 9 * 60, "112", "Edif. de Básicas", "Dr. Miguel Ángel Cruz", 0xFF6C1D45, SyncStatus.SYNCED),
                ScheduleTemplate("Ingeniería de Métodos", 2, 9 * 60, 11 * 60, "Lab. Ergonomía", "Edif. de Ingeniería", "Ing. Patricia Ortega", 0xFF1E7A5C, SyncStatus.SYNCED),
                ScheduleTemplate("Control Estadístico de Calidad", 3, 11 * 60, 13 * 60, "215", "Edif. de Ingeniería", "M. en I. Jorge Navarro", 0xFF1565C0, SyncStatus.SYNCED),
                ScheduleTemplate("Logística y Cadena de Suministro", 4, 8 * 60, 10 * 60, "305", "Edif. Social", "M. en A. Claudia Reyes", 0xFFB26A00, SyncStatus.PENDING),
                ScheduleTemplate("Termodinámica Aplicada", 5, 10 * 60, 12 * 60, "Lab. Pesados", "Edif. de Ingeniería", "Ing. Arturo Jiménez", 0xFF6A1B9A, SyncStatus.SYNCED),
                ScheduleTemplate("Seminario de Manufactura", 6, 9 * 60, 11 * 60, "202", "Edif. de Graduados", "Ing. Fernanda Silva", 0xFF00838F, SyncStatus.SYNCED)
            )
            else -> listOf(
                ScheduleTemplate("Programación Móvil Android", 1, 8 * 60, 10 * 60, "Lab. Móvil 1", "Edif. de Cómputo", "M. en C. Javier Paredes", 0xFF6C1D45, SyncStatus.SYNCED),
                ScheduleTemplate("Arquitectura de Software", 2, 10 * 60, 12 * 60, "208", "Edif. de Ingeniería", "Dra. Adriana Campos", 0xFF1E7A5C, SyncStatus.SYNCED),
                ScheduleTemplate("Bases de Datos Avanzadas", 3, 9 * 60, 11 * 60, "Lab. BD-1", "Edif. de Cómputo", "Ing. Luis Fernando Díaz", 0xFF1565C0, SyncStatus.SYNCED),
                ScheduleTemplate("Sistemas Operativos", 4, 11 * 60, 13 * 60, "304", "Edif. de Ingeniería", "M. en I. Raúl Serrano", 0xFFB26A00, SyncStatus.PENDING),
                ScheduleTemplate("Ingeniería de Pruebas y QA", 5, 8 * 60, 10 * 60, "210", "Edif. Cultural", "Ing. Mariana Vázquez", 0xFF6A1B9A, SyncStatus.SYNCED),
                ScheduleTemplate("Gestión de Proyectos TI", 6, 9 * 60, 11 * 60, "105", "Edif. de Graduados", "M. en A. Óscar Estrada", 0xFF00838F, SyncStatus.SYNCED)
            )
        }

        templates.forEachIndexed { idx, item ->
            classScheduleDao.upsert(
                ClassScheduleEntity(
                    id = "${DEMO_ID_PREFIX}${spec.id}_sched_$idx",
                    subjectName = item.subjectName,
                    dayOfWeek = item.dayOfWeek,
                    startMinutes = item.startMinutes,
                    endMinutes = item.endMinutes,
                    classroom = item.classroom,
                    building = item.building,
                    professor = item.professor,
                    colorHex = item.colorHex,
                    syncStatus = item.syncStatus,
                    updatedAt = now,
                    isDeleted = false,
                    ownerUserId = spec.id
                )
            )
        }
    }

    private suspend fun seedExamsFor(spec: DemoStudentSpec, now: Long) {
        val today = LocalDate.now().toEpochDay()
        val exams = when (spec.id) {
            "demo_ciencias" -> listOf(
                Triple("Ing. de Software", today + 2, "204 • Patrones MVVM y Diagramas UML"),
                Triple("Seguridad Informática", today + 5, "302 • Criptografía simétrica y hash SHA-256"),
                Triple("Inteligencia Artificial", today + 9, "401 • Redes neuronales y búsqueda heurística")
            )
            "demo_industrial" -> listOf(
                Triple("Investigación de Operaciones", today + 2, "112 • Método Simplex y dualidad"),
                Triple("Control Estadístico de Calidad", today + 6, "215 • Cartas de control X-R y Six Sigma"),
                Triple("Logística y Cadena de Suministro", today + 10, "305 • Modelos de inventario EOQ")
            )
            else -> listOf(
                Triple("Programación Móvil Android", today + 2, "Lab. Móvil 1 • Jetpack Compose, Room y WorkManager"),
                Triple("Arquitectura de Software", today + 5, "208 • Clean Architecture y Repository Pattern"),
                Triple("Bases de Datos Avanzadas", today + 8, "Lab. BD-1 • Transacciones ACID e índices")
            )
        }

        exams.forEachIndexed { idx, (subject, epochDay, meta) ->
            val classroom = meta.substringBefore(" • ")
            val topics = meta.substringAfter(" • ")
            examDao.upsert(
                ExamEntity(
                    id = "${DEMO_ID_PREFIX}${spec.id}_exam_$idx",
                    subjectName = subject,
                    scheduleId = "${DEMO_ID_PREFIX}${spec.id}_sched_$idx",
                    examDateEpochDay = epochDay,
                    examTimeMinutes = 9 * 60 + idx * 60,
                    classroom = classroom,
                    topics = topics,
                    reminderScheduledAt = null,
                    syncStatus = if (idx == 1) SyncStatus.PENDING else SyncStatus.SYNCED,
                    updatedAt = now,
                    isDeleted = false,
                    ownerUserId = spec.id
                )
            )
        }
    }

    private suspend fun seedTasksFor(spec: DemoStudentSpec, now: Long) {
        val today = LocalDate.now().toEpochDay()
        val tasks = when (spec.id) {
            "demo_ciencias" -> listOf(
                TaskTemplate("Prototipo UI Material 3", "Entrega de arquitectura y flujo offline-first", "Ing. de Software", today + 1, TaskPriority.HIGH, false, SyncStatus.PENDING),
                TaskTemplate("Práctica de replicación", "Configurar nodos y pruebas de latencia", "Bases de Datos Distribuidas", today + 3, TaskPriority.MEDIUM, false, SyncStatus.SYNCED),
                TaskTemplate("Reporte OWASP Mobile", "Análisis de almacenamiento seguro local", "Seguridad Informática", today + 4, TaskPriority.HIGH, false, SyncStatus.SYNCED),
                TaskTemplate("Avance de tesina", "Revisión bibliográfica capítulo 1", "Taller de Titulación", today - 1, TaskPriority.LOW, true, SyncStatus.SYNCED)
            )
            "demo_industrial" -> listOf(
                TaskTemplate("Modelo de programación lineal", "Resolver caso de planta automotriz en Solver", "Investigación de Operaciones", today + 1, TaskPriority.HIGH, false, SyncStatus.PENDING),
                TaskTemplate("Estudio de tiempos y movimientos", "Cronometraje de estación de ensamble", "Ingeniería de Métodos", today + 3, TaskPriority.MEDIUM, false, SyncStatus.SYNCED),
                TaskTemplate("Muestreo de aceptación", "Curva característica de operación", "Control Estadístico de Calidad", today + 6, TaskPriority.MEDIUM, false, SyncStatus.SYNCED),
                TaskTemplate("Mapa de flujo de valor", "Entrega de VSM actual y futuro", "Seminario de Manufactura", today - 1, TaskPriority.LOW, true, SyncStatus.SYNCED)
            )
            else -> listOf(
                TaskTemplate("Entrega proyecto UPIGo", "Presentación de credencial digital y sincronización offline", "Programación Móvil Android", today + 1, TaskPriority.HIGH, false, SyncStatus.PENDING),
                TaskTemplate("Diagramas Mermaid y ADR", "Documentar capa SSOT y Room", "Arquitectura de Software", today + 2, TaskPriority.HIGH, false, SyncStatus.SYNCED),
                TaskTemplate("Plan de pruebas unitarias", "Cobertura de validadores y ViewModels", "Ingeniería de Pruebas y QA", today + 4, TaskPriority.MEDIUM, false, SyncStatus.SYNCED),
                TaskTemplate("Bitácora de laboratorio", "Práctica de hilos y concurrencia", "Sistemas Operativos", today - 1, TaskPriority.LOW, true, SyncStatus.SYNCED)
            )
        }

        tasks.forEachIndexed { idx, item ->
            taskDao.upsert(
                TaskEntity(
                    id = "${DEMO_ID_PREFIX}${spec.id}_task_$idx",
                    title = item.title,
                    description = item.description,
                    subjectName = item.subjectName,
                    scheduleId = "${DEMO_ID_PREFIX}${spec.id}_sched_$idx",
                    dueDateEpochDay = item.dueEpochDay,
                    dueTimeMinutes = 23 * 60 + 59,
                    priority = item.priority,
                    isCompleted = item.isCompleted,
                    notePhotoLocalPath = null,
                    notePhotoRemoteUrl = null,
                    reminderScheduledAt = null,
                    syncStatus = item.syncStatus,
                    updatedAt = now,
                    isDeleted = false,
                    ownerUserId = spec.id
                )
            )
        }
    }

    private suspend fun seedAcademicRecordsFor(spec: DemoStudentSpec, now: Long) {
        val records = when (spec.id) {
            "demo_ciencias" -> listOf(
                AcademicTemplate("Fundamentos de Programación", 1, "2024-1", 9.5, 8.0, false, SyncStatus.SYNCED),
                AcademicTemplate("Matemáticas Discretas", 1, "2024-1", 9.0, 7.5, false, SyncStatus.SYNCED),
                AcademicTemplate("Estructura de Datos", 2, "2024-2", 9.8, 8.0, false, SyncStatus.SYNCED),
                AcademicTemplate("Probabilidad y Estadística", 2, "2024-2", 9.2, 7.0, false, SyncStatus.SYNCED),
                AcademicTemplate("Análisis y Diseño de Sistemas", 3, "2025-1", 9.6, 8.0, false, SyncStatus.SYNCED),
                AcademicTemplate("Sistemas Operativos", 3, "2025-1", 9.7, 7.5, false, SyncStatus.SYNCED),
                AcademicTemplate("Ingeniería de Software", 4, "2025-2", null, 8.0, true, SyncStatus.PENDING),
                AcademicTemplate("Inteligencia Artificial", 4, "2025-2", null, 8.0, true, SyncStatus.SYNCED)
            )
            "demo_industrial" -> listOf(
                AcademicTemplate("Cálculo Diferencial e Integral", 1, "2025-1", 8.5, 8.0, false, SyncStatus.SYNCED),
                AcademicTemplate("Química Industrial", 1, "2025-1", 8.8, 7.0, false, SyncStatus.SYNCED),
                AcademicTemplate("Estática y Dinámica", 2, "2025-2", 9.0, 8.0, false, SyncStatus.SYNCED),
                AcademicTemplate("Álgebra Lineal", 2, "2025-2", 8.7, 7.5, false, SyncStatus.SYNCED),
                AcademicTemplate("Procesos de Manufactura", 3, "2026-1", 9.4, 8.0, false, SyncStatus.SYNCED),
                AcademicTemplate("Investigación de Operaciones", 3, "2026-1", null, 8.0, true, SyncStatus.PENDING),
                AcademicTemplate("Ingeniería de Métodos", 3, "2026-1", null, 7.5, true, SyncStatus.SYNCED)
            )
            else -> listOf(
                AcademicTemplate("Algoritmos y Programación", 1, "2024-2", 9.4, 8.0, false, SyncStatus.SYNCED),
                AcademicTemplate("Cálculo Vectorial", 1, "2024-2", 8.6, 7.5, false, SyncStatus.SYNCED),
                AcademicTemplate("Programación Orientada a Objetos", 2, "2025-1", 9.7, 8.0, false, SyncStatus.SYNCED),
                AcademicTemplate("Bases de Datos", 2, "2025-1", 9.3, 8.0, false, SyncStatus.SYNCED),
                AcademicTemplate("Redes de Computadoras", 3, "2025-2", 8.8, 7.5, false, SyncStatus.SYNCED),
                AcademicTemplate("Desarrollo Web Avanzado", 3, "2025-2", 9.1, 8.0, false, SyncStatus.SYNCED),
                AcademicTemplate("Programación Móvil Android", 4, "2026-1", null, 8.0, true, SyncStatus.PENDING),
                AcademicTemplate("Arquitectura de Software", 4, "2026-1", null, 8.0, true, SyncStatus.SYNCED)
            )
        }

        records.forEachIndexed { idx, item ->
            academicRecordDao.upsert(
                AcademicRecordEntity(
                    id = "${DEMO_ID_PREFIX}${spec.id}_acad_$idx",
                    subjectName = item.subjectName,
                    semester = item.semester,
                    periodLabel = item.periodLabel,
                    grade = item.grade,
                    credits = item.credits,
                    isInProgress = item.isInProgress,
                    syncStatus = item.syncStatus,
                    updatedAt = now,
                    isDeleted = false,
                    ownerUserId = spec.id
                )
            )
        }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    private data class ScheduleTemplate(
        val subjectName: String,
        val dayOfWeek: Int,
        val startMinutes: Int,
        val endMinutes: Int,
        val classroom: String,
        val building: String,
        val professor: String,
        val colorHex: Long,
        val syncStatus: SyncStatus
    )

    private data class TaskTemplate(
        val title: String,
        val description: String,
        val subjectName: String,
        val dueEpochDay: Long,
        val priority: TaskPriority,
        val isCompleted: Boolean,
        val syncStatus: SyncStatus
    )

    private data class AcademicTemplate(
        val subjectName: String,
        val semester: Int,
        val periodLabel: String,
        val grade: Double?,
        val credits: Double?,
        val isInProgress: Boolean,
        val syncStatus: SyncStatus
    )

    companion object {
        const val DEMO_ID_PREFIX = "demo_"
    }
}
