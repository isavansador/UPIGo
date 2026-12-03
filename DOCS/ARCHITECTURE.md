# Arquitectura Técnica de UPIGo

UPIGo es una aplicación móvil nativa en Android (Kotlin + Jetpack Compose + Material Design 3) orientada a la comunidad estudiantil del **IPN – UPIICSA** (y adaptable a cualquier institución educativa). Su arquitectura combina **MVVM estricto**, **Clean Domain UseCases**, **Repository Pattern** y persistencia **Offline-First con Single Source of Truth (SSOT)** en Room + DataStore, respaldada por sincronización reactiva en segundo plano mediante `WorkManager` + `ConnectivityManager` y capa remota encapsulada en Firebase.

---

## 1. Diagrama de Componentes (Mermaid)

```mermaid
flowchart TD
    subgraph APP["Aplicación y DI (Hilt)"]
        AppClass["UPIGoApplication (@HiltAndroidApp)\nHiltWorkerFactory + AutoSyncObserver"]
        DI["Módulos Hilt (di/*)\nDatabaseModule | RepositoryModule\nRemoteModule | SyncModule | HardwareModule"]
        AppClass --> DI
    end

    subgraph UI["Capa de Presentación (ui/)"]
        MainAct["MainActivity (@AndroidEntryPoint)\nMainViewModel"]
        Nav["UpigoNavHost + UpigoRoute\nAuth Gate + BottomBar (6 tabs)"]
        AuthUI["LoginScreen / RegisterScreen\nAuthViewModel (SavedStateHandle)"]
        ModUI["6 Módulos + ViewModels (StateFlow; SavedStateHandle en Auth y 5 formularios)\nDashboard | Credential | Schedule\nAgenda | Academic | Settings"]
        SharedUI["ui/theme (Guinda M3 Claro/Oscuro)\nui/components (UiState 4 estados, ShimmerBox,\nSyncStatusBadge, ConnectivityBanner,\nCameraCaptureDialog, PermissionRationaleDialog)"]

        MainAct --> Nav
        Nav --> AuthUI
        Nav --> ModUI
        AuthUI --> SharedUI
        ModUI --> SharedUI
    end

    subgraph CORE["Hardware y Notificaciones (core/)"]
        HW["core/hardware\nCameraCaptureHelper | ImageCompressor (IO)\nBarcodeQrGenerator (Default) | PermissionUtils"]
        NOTIF["core/notifications\nReminderHookImpl | WorkManagerReminderScheduler\nReminderWorker | ReminderAlarmReceiver\nNotificationHelper (NotificationCompat)"]
    end

    subgraph DOMAIN["Capa de Dominio (domain/ — Kotlin puro)"]
        Models["domain/model\nAuthSession | StudentCredential | ClassSchedule\nExam | StudyTask | AcademicRecord\nAcademicStats | UserSettings\nSyncStatus / SyncOutcome / SyncSummary (SyncState.kt)"]
        RepoIfaces["domain/repository\nAuthRepository | CredentialRepository\nScheduleRepository | AgendaRepository\nAcademicRepository | SettingsRepository | ReminderHook"]
        UseCases["domain/usecase\nValidateRequiredFieldUseCase | ValidateEmailUseCase\nValidateBoletaUseCase | ValidateScheduleTimeUseCase\nValidateGradeUseCase | CalculateAcademicStatsUseCase\nTriggerSyncUseCase"]
    end

    subgraph DATA["Capa de Datos SSOT (data/local & data/repository)"]
        Repos["data/repository (*RepositoryImpl + EntityMappers)\nAuth | Credential | Schedule\nAgenda | Academic | Settings"]
        RoomDB["data/local/UpigoDatabase (Room SSOT v1)\nStudentProfileDao | ClassScheduleDao\nExamDao | TaskDao | AcademicRecordDao\nRoomConverters | SubjectScheduleWithAssessments"]
        Prefs["data/local/preferences\nUserPreferencesDataStore\n(DataStore Preferences + LOCAL_ACCOUNTS)"]
    end

    subgraph SYNC["Motor Offline-First y Sync (data/sync/)"]
        NetMon["ConnectivityManagerNetworkMonitor\n(NetworkMonitor.isOnline)"]
        Observer["AutoSyncObserver\n(transición offline -> online)"]
        Sched["WorkManagerSyncScheduler\n(OneTimeWorkRequest + NetworkType.CONNECTED)"]
        Worker["SyncWorker (@HiltWorker)"]
        Coord["SyncCoordinator (Mutex push/pull + LWW)"]

        NetMon --> Observer
        Observer --> Coord
        Coord --> Sched
        Sched --> Worker
        Worker --> Coord
    end

    subgraph REMOTE["Capa Remota Segura (data/remote/)"]
        ClientProv["FirebaseClientProvider (CloudConfigProvider)\nisCloudConfigured + *OrNull()"]
        RemoteAuth["FirebaseAuthDataSource\n(RemoteAuthDataSource)"]
        RemoteSync["FirestoreSyncDataSource\n(RemoteSyncDataSource + RemoteDtos.kt map mappers)"]
        RemoteMedia["FirebaseStorageMediaDataSource\n(RemoteMediaDataSource)"]

        ClientProv --> RemoteAuth
        ClientProv --> RemoteSync
        ClientProv --> RemoteMedia
    end

    MainAct --> HW
    AuthUI --> UseCases
    ModUI --> UseCases
    ModUI --> RepoIfaces
    ModUI --> HW
    ModUI --> NOTIF

    UseCases --> RepoIfaces
    RepoIfaces -. implementado por .-> Repos
    Repos --> RoomDB
    Repos --> Prefs
    Repos --> NOTIF
    Repos --> Coord
    Repos --> RemoteAuth

    Coord --> RoomDB
    Coord --> Prefs
    Coord --> ClientProv
    Coord --> RemoteAuth
    Coord --> RemoteSync
    Coord --> RemoteMedia
```

### Inventario de Módulos Hilt (`com.upigo.app.di`)

| Módulo DI | Responsabilidad |
|---|---|
| `DatabaseModule` | Provee `UpigoDatabase` (instancia singleton `"upigo_database"`), los 5 DAOs (`StudentProfileDao`, `ClassScheduleDao`, `ExamDao`, `TaskDao`, `AcademicRecordDao`) y `DataStore<Preferences>` (`"upigo_preferences"`). |
| `RepositoryModule` | Vincula las 6 implementaciones `*RepositoryImpl` a sus interfaces de dominio, `ReminderHookImpl -> ReminderHook` y `UserPreferencesDataStore -> SyncPreferences`. |
| `RemoteModule` | Vincula `FirebaseClientProvider -> CloudConfigProvider`, `FirebaseAuthDataSource -> RemoteAuthDataSource`, `FirestoreSyncDataSource -> RemoteSyncDataSource` y `FirebaseStorageMediaDataSource -> RemoteMediaDataSource`. |
| `SyncModule` | Vincula `ConnectivityManagerNetworkMonitor -> NetworkMonitor` y `WorkManagerSyncScheduler -> SyncWorkScheduler`; provee `WorkManager` y `@ApplicationScope CoroutineScope(SupervisorJob() + Dispatchers.Default)`. |
| `HardwareModule` | Vincula `WorkManagerReminderScheduler -> ReminderScheduler`. |

---

## 2. Diagrama Entidad-Relación de Room (Mermaid)

El esquema exportado de `UpigoDatabase` (versión `1`, archivo `app/schemas/com.upigo.app.data.local.UpigoDatabase/1.json`) define 5 tablas SSOT con soporte de cola de sincronización (`syncStatus`, `updatedAt`) y borrado lógico (`isDeleted`):

```mermaid
erDiagram
    student_profiles {
        TEXT id PK
        TEXT userId "INDEX"
        TEXT fullName
        TEXT boleta
        TEXT email
        TEXT career
        TEXT institution
        TEXT avatarLocalPath "nullable"
        TEXT avatarRemoteUrl "nullable"
        TEXT credentialFrontLocalPath "nullable"
        TEXT credentialFrontRemoteUrl "nullable"
        TEXT credentialBackLocalPath "nullable"
        TEXT credentialBackRemoteUrl "nullable"
        TEXT syncStatus "INDEX (PENDING|SYNCED|ERROR)"
        INTEGER updatedAt
        INTEGER isDeleted
    }

    class_schedules {
        TEXT id PK
        TEXT subjectName
        INTEGER dayOfWeek "INDEX (1..6 L-S)"
        INTEGER startMinutes
        INTEGER endMinutes
        TEXT classroom
        TEXT building
        TEXT professor
        INTEGER colorHex
        TEXT syncStatus "INDEX (PENDING|SYNCED|ERROR)"
        INTEGER updatedAt
        INTEGER isDeleted
    }

    exams {
        TEXT id PK
        TEXT subjectName
        TEXT scheduleId FK "nullable, INDEX, ON DELETE SET NULL"
        INTEGER examDateEpochDay "INDEX"
        INTEGER examTimeMinutes
        TEXT classroom
        TEXT topics
        INTEGER reminderScheduledAt "nullable"
        TEXT syncStatus "INDEX (PENDING|SYNCED|ERROR)"
        INTEGER updatedAt
        INTEGER isDeleted
    }

    tasks {
        TEXT id PK
        TEXT title
        TEXT description
        TEXT subjectName
        TEXT scheduleId FK "nullable, INDEX, ON DELETE SET NULL"
        INTEGER dueDateEpochDay "INDEX"
        INTEGER dueTimeMinutes
        TEXT priority "LOW|MEDIUM|HIGH"
        INTEGER isCompleted
        TEXT notePhotoLocalPath "nullable"
        TEXT notePhotoRemoteUrl "nullable"
        INTEGER reminderScheduledAt "nullable"
        TEXT syncStatus "INDEX (PENDING|SYNCED|ERROR)"
        INTEGER updatedAt
        INTEGER isDeleted
    }

    academic_records {
        TEXT id PK
        TEXT subjectName
        INTEGER semester "INDEX"
        TEXT periodLabel
        REAL grade "nullable (0.0..10.0)"
        REAL credits "nullable"
        INTEGER isInProgress
        TEXT syncStatus "INDEX (PENDING|SYNCED|ERROR)"
        INTEGER updatedAt
        INTEGER isDeleted
    }

    class_schedules ||--o{ exams : "scheduleId -> id (ON DELETE SET NULL)"
    class_schedules ||--o{ tasks : "scheduleId -> id (ON DELETE SET NULL)"
```

### Convenciones y Relaciones del Esquema Local

- **Relación compuesta (`SubjectScheduleWithAssessments`)**: `ClassScheduleDao.observeSchedulesWithAssessments()` utiliza `@Transaction` y `@Relation(parentColumn = "id", entityColumn = "scheduleId")` para agrupar cada `ClassScheduleEntity` con sus `List<ExamEntity>` y `List<TaskEntity>` asociados.
- **Integridad referencial ante `@Upsert`**: Todos los DAOs usan `@Upsert` (en lugar de `@Insert(onConflict = REPLACE)`) para actualizar registros existentes en sitio sin disparar borrados implícitos que pongan en `NULL` las llaves foráneas `scheduleId` en `exams` y `tasks`.
- **Conversión de tipos (`RoomConverters`)**: Convierte `SyncStatus` (`PENDING`, `SYNCED`, `ERROR`) y `TaskPriority` (`LOW`, `MEDIUM`, `HIGH`) a `TEXT` en SQLite.
- **Borrado lógico (`isDeleted`) y `markSynced` seguro**: Las consultas de UI filtran `isDeleted = 0`, mientras que `getPendingForSync()` incluye filas con `syncStatus != 'SYNCED'` (incluyendo `isDeleted = 1`) para propagar eliminaciones a Firestore antes de limpiar/confirmar. La confirmación usa `WHERE id = :id AND updatedAt = :expectedUpdatedAt` para no marcar como `SYNCED` un registro editado localmente mientras el push estaba en vuelo.

---

## 3. Mapa de Navegación (`UpigoRoute` y `UpigoNavHost`)

El flujo de navegación está protegido por un **Auth Gate obligatorio** observado desde `MainViewModel` (`AuthRepository.observeSession()` + `SettingsRepository.observeSettings()`). Mientras la sesión inicial carga, `MainActivity` muestra `DefaultShimmerSkeleton`; una vez lista, `UpigoNavHost` controla la transición entre autenticación y las 6 pestañas principales de la `NavigationBar`.

```mermaid
flowchart LR
    Start(("Inicio App\nMainViewModel")) -->|isLoggedIn == false| Login["UpigoRoute.Login\n(auth/login)\nLoginScreen"]
    Start -->|isLoggedIn == true| Dashboard

    Login <-->|"Ir a registro /\npopBackStack"| Register["UpigoRoute.Register\n(auth/register)\nRegisterScreen"]

    Login -->|"Login exitoso\n(popUpTo(0))"| Dashboard
    Register -->|"Registro exitoso\n(popUpTo(0))"| Dashboard

    subgraph BottomBar["Bottom Navigation Bar (UpigoBottomNavItems)"]
        Dashboard["UpigoRoute.Dashboard\n(main/dashboard)\nInicio"]
        Credential["Credencial\nmain/credential"]
        Schedule["Horario\nmain/schedule"]
        Agenda["Agenda\nmain/agenda"]
        Academic["Historial\nmain/academic"]
        Settings["Ajustes\nmain/settings"]
    end

    Dashboard -->|"Accesos rápidos\n(navigateSingleTopTab)"| Credential
    Dashboard -->|"Accesos rápidos"| Schedule
    Dashboard -->|"Accesos rápidos"| Agenda
    Dashboard -->|"Accesos rápidos"| Academic

    Credential --- CredUI["Flip 3D frente/reverso\nSheet edición + CameraCaptureDialog\n+ Galería + PermissionRationaleDialog"]
    Schedule --- SchedUI["Selector L-S / Vista semanal\nModalBottomSheet CRUD materia"]
    Agenda --- AgendaUI["Calendario mensual/semanal\nModalBottomSheet Examen y Tarea\n+ CameraCaptureDialog + Recordatorios"]
    Academic --- AcadUI["Gráficas Canvas + Grupos por semestre\nModalBottomSheet CRUD calificación"]
    Settings --- SettUI["Institución, Tema, Recordatorios\nSync manual y Cerrar sesión"]

    Settings -->|"signOut() -> isLoggedIn == false\n(popUpTo(0))"| Login
```

### Tabla de Rutas y Destinos

| Ruta (`UpigoRoute`) | Path | Pantalla / ViewModel | Bottom Bar | Subflujos / Modales internos |
|---|---|---|---|---|
| `UpigoRoute.Login` | `auth/login` | `LoginScreen` + `AuthViewModel` | No | Aviso automático de Modo Local si falta `google-services.json`, enlace a `RegisterScreen`. |
| `UpigoRoute.Register` | `auth/register` | `RegisterScreen` + `AuthViewModel` | No | Selector IPN / otra institución, validación de boleta/matrícula, creación de `StudentProfile`. |
| `UpigoRoute.Dashboard` | `main/dashboard` | `DashboardScreen` + `DashboardViewModel` | Sí (`Inicio`) | Banner `ConnectivityBanner` + botón `"Sincronizar ahora"`, resumen del día y accesos rápidos. |
| `UpigoRoute.Credential` | `main/credential` | `CredentialScreen` + `CredentialViewModel` | Sí (`Credencial`) | Tarjeta 3D flip frente/reverso, QR y Code128 offline, CameraX (`CameraCaptureDialog`) + galería, editor de datos. |
| `UpigoRoute.Schedule` | `main/schedule` | `ScheduleScreen` + `ScheduleViewModel` | Sí (`Horario`) | Filtro Lunes–Sábado / vista semanal completa, hoja modal CRUD de materias con color y validación horaria. |
| `UpigoRoute.Agenda` | `main/agenda` | `AgendaScreen` + `AgendaViewModel` | Sí (`Agenda`) | Calendario mensual/semanal con marcadores, hojas modales CRUD de exámenes y tareas (foto de apuntes con CameraX y recordatorios). |
| `UpigoRoute.Academic` | `main/academic` | `AcademicScreen` + `AcademicViewModel` | Sí (`Historial`) | Promedios en tiempo real, gráficas nativas en `Canvas`, historial agrupado por semestre, hoja modal CRUD de materias. |
| `UpigoRoute.Settings` | `main/settings` | `SettingsScreen` + `SettingsViewModel` | Sí (`Ajustes`) | Configuración de institución, tema (Claro/Oscuro/Sistema), anticipación de recordatorios, estado cloud/local y cierre de sesión. |

---

## 4. Justificación Técnica: MVVM + Repository Pattern + Offline-First

1. **Conectividad intermitente en campus (IPN – UPIICSA)**: En salones, laboratorios o sótanos sin señal móvil, el estudiante necesita consultar su credencial digital (QR/código de barras), su horario y su agenda al instante, así como registrar tareas, calificaciones o fotografías de apuntes. Al usar **Room como Single Source of Truth (SSOT)**, toda escritura local persiste de inmediato en disco en menos de 1 segundo con estado `syncStatus = SyncStatus.PENDING` (`Naranja`), sin bloquear la UI ni depender de la red.
2. **Desacoplamiento estricto por capas (UI → ViewModel → UseCase/Repository → Local/Remote)**:
   - **Presentación (`ui/`)**: Los Composables observan `StateFlow<UiState<T>>` con los 4 estados obligatorios (`Loading` shimmer, `Empty` con CTA, `Error` con reintento y `Content`) y preservan borradores de formulario ante rotación o recreación de proceso mediante `SavedStateHandle` + `verticalScroll` + `imePadding`.
   - **Dominio (`domain/`)**: Los casos de uso de validación (`ValidateBoletaUseCase`, `ValidateEmailUseCase`, `ValidateRequiredFieldUseCase`, `ValidateScheduleTimeUseCase`, `ValidateGradeUseCase`) y cálculo (`CalculateAcademicStatsUseCase`) son **Kotlin puro** sin dependencias `android.*`, permitiendo probar la lógica de negocio directamente en la JVM.
   - **Datos (`data/`)**: Los `*RepositoryImpl` exponen `Flow` reactivos directamente desde los DAOs de Room y delegan la red a interfaces (`RemoteAuthDataSource`, `RemoteSyncDataSource`, `RemoteMediaDataSource`) protegidas por `FirebaseClientProvider.isCloudConfigured`. Esto evita colapsos si falta `google-services.json` y habilita pruebas unitarias deterministas con dobles en memoria.
3. **Sincronización reactiva y resolución de conflictos**:
   - Cuando `ConnectivityManagerNetworkMonitor` detecta una transición de desconectado a conectado, `AutoSyncObserver` programa a `SyncWorker` mediante `WorkManagerSyncScheduler` (`Constraints(NetworkType.CONNECTED)` y backoff exponencial de 30s).
   - `SyncCoordinator` protege la ejecución concurrente con un `Mutex`: sube primero las imágenes comprimidas a Firebase Storage (`RemoteMediaDataSource`), empuja las entidades `PENDING` (incluidos los soft-deletes `isDeleted = true`) a Firestore y descarga los cambios remotos incrementales (`whereGreaterThan("updatedAt", lastSync)`) en orden seguro para las llaves foráneas (`schedules` antes que `exams` y `tasks`), aplicando política **Last-Write-Wins (LWW)** por marca de tiempo `updatedAt`.
4. **Aislamiento de hilos**: Toda consulta/escritura de Room, compresión de imágenes (`ImageCompressor`) y llamada a Firebase corre en `Dispatchers.IO`, mientras que la generación de matrices QR/Code128 (`BarcodeQrGenerator`) y cálculos estadísticos corren en `Dispatchers.Default`, manteniendo el hilo principal libre para animaciones y gestos a 60+ fps.
