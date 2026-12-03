# Registro de Auditoría Técnica e Incidencias (AI Audit Log)

Este documento registra los desafíos técnicos reales identificados y resueltos durante las 5 fases de desarrollo de **UPIGo**, junto con la evidencia de verificación en el código fuente y compilación.

---

## 1. Fase 1 — Fallo de `jlink.exe` en `:app:androidJdkImage` con OpenJDK `26.0.2` y ausencia de JDK 17

- **Problema detectado**: Al compilar con el JDK predeterminado del entorno (OpenJDK `26.0.2`), la tarea `:app:androidJdkImage` de AGP `9.0.1` (`JdkImageTransform`) fallaba invocando `jlink.exe` (código de salida `1`). Adicionalmente, no existía un JDK 17 instalado localmente para satisfacer `jvmToolchain(17)`.
- **Causa raíz**: Incompatibilidad entre la versión de `jlink.exe` de OpenJDK 26 y la generación de imágenes JDK para `compileSdk = 35`, sumado a la descarga/provisión bloqueada de toolchains.
- **Solución aplicada**:
  - Se ejecuta Gradle usando el JBR incluido en Android Studio (`25.0.3` en `C:\Users\river\scoop\apps\android-studio\current\jbr`) sin fijar rutas locales en `gradle.properties`.
  - En `app/build.gradle.kts` se configuró `compileOptions` con `JavaVersion.VERSION_17` y `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }` sin declarar `jvmToolchain(17)`, generando bytecode JVM 17 (`major version: 61`).

---

## 2. Fase 1 — Kotlin integrado en AGP `9.0.1` y fijación de dependencias para `compileSdk = 35`

- **Problema detectado**: Aplicar el plugin `org.jetbrains.kotlin.android` junto con AGP `9.0.1` genera conflicto porque AGP 9 ya integra el soporte Kotlin (`2.3.20`). Asimismo, dependencias más recientes de AndroidX requerían `compileSdk = 36`, y Firebase BoM `34.6.0` eliminó los artefactos con sufijo `-ktx`.
- **Solución aplicada**:
  - Se omitió `org.jetbrains.kotlin.android` en `build.gradle.kts` y `app/build.gradle.kts`, manteniendo `android.application`, `compose.compiler`, `ksp` (`2.3.14`) y `hilt` (`2.60.1`).
  - Se fijó `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`, `androidx.core:core-ktx:1.16.0` y `androidx.compose:compose-bom:2025.08.00`.
  - Se declararon los módulos unificados de Firebase BoM `34.6.0`: `com.google.firebase:firebase-auth`, `com.google.firebase:firebase-firestore` y `com.google.firebase:firebase-storage` (junto con `kotlinx-coroutines-play-services:1.10.2`).

---

## 3. Fases 1 y 2 — Protección ante ausencia de `google-services.json` en compilación y ejecución

- **Problema detectado**: Aplicar `com.google.gms.google-services` de forma incondicional rompe la compilación Gradle si no existe `app/google-services.json`. Además, las dependencias AAR de Firebase fusionan `FirebaseInitProvider` en el manifiesto; invocar `FirebaseApp.getInstance()` o `FirebaseAuth.getInstance()` sin inicialización lanza `IllegalStateException`.
- **Solución aplicada**:
  - `app/build.gradle.kts` aplica `com.google.gms.google-services` condicionalmente solo cuando `file("google-services.json").exists()` es verdadero, y `.gitignore` excluye `google-services.json`.
  - `FirebaseClientProvider` (`CloudConfigProvider`) evalúa de forma segura `FirebaseApp.getApps(context).isNotEmpty()` y expone `getAuthOrNull()`, `getFirestoreOrNull()` y `getStorageOrNull()` retornando `null` cuando no hay configuración cloud.
  - `AuthRepositoryImpl` y `SyncCoordinator` operan en Modo Local (`RemoteAuthResult.CloudUnavailable` → autenticación local SHA-256 en `UserPreferencesDataStore` y `SyncOutcome.LocalOnly`), mientras que `LoginScreen`, `ConnectivityBanner` y `SettingsScreen` muestran avisos claros al usuario sin colapsos.

---

## 4. Fase 2 — Pérdida de llaves foráneas por `REPLACE`, condición de carrera en `markSynced` y ciclo DI en Sync

- **Problema detectado**:
  1. Usar `@Insert(onConflict = OnConflictStrategy.REPLACE)` en `ClassScheduleEntity` ejecuta un `DELETE + INSERT` interno en SQLite, lo que disparaba `ForeignKey.SET_NULL` y nulificaba `scheduleId` en `exams` y `tasks`.
  2. Marcar un registro como `SYNCED` únicamente por `id` podía sobrescribir ediciones locales hechas mientras una sincronización estaba en curso.
  3. Inyectar `NetworkMonitor` directamente en `SyncCoordinator` y usar el inicializador por defecto de `WorkManager` creaba acoplamientos circulares y conflicto con `HiltWorkerFactory`.
- **Solución aplicada**:
  - Se estandarizó `@Upsert` en los 5 DAOs (`StudentProfileDao`, `ClassScheduleDao`, `ExamDao`, `TaskDao`, `AcademicRecordDao`), actualizando filas existentes sin cascadas `SET_NULL`.
  - `markSynced(id, expectedUpdatedAt)` actualiza `syncStatus = 'SYNCED'` únicamente cuando `updatedAt == :expectedUpdatedAt`.
  - Se extrajo `AutoSyncObserver`, iniciado desde `UPIGoApplication.onCreate()` (donde también se provee `Configuration.Builder().setWorkerFactory(hiltWorkerFactory)` de forma perezosa y se remueve `androidx.work.WorkManagerInitializer` en `AndroidManifest.xml`), escuchando transiciones `false -> true` de `NetworkMonitor.isOnline` para disparar `SyncCoordinator.scheduleSync()`.

---

## 5. Fases 2 y 3 — Aislamiento de dominio en Kotlin puro y soporte de pruebas unitarias en JDK 25

- **Problema detectado**: El uso de `android.util.Patterns.EMAIL_ADDRESS` en pruebas JVM puras (`unitTests.isReturnDefaultValues = true`) retorna `null` o stubs vacíos, invalidando las pruebas de validación. Por otro lado, MockK / Byte Buddy requerían un argumento explícito en la JVM 25/26 del entorno de compilación.
- **Solución aplicada**:
  - Se implementaron expresiones regulares y validadores en Kotlin puro dentro de `domain/usecase/validation/` (`ValidateEmailUseCase`, `ValidateBoletaUseCase`, `ValidateRequiredFieldUseCase`, `ValidateScheduleTimeUseCase`, `ValidateGradeUseCase`) y `CalculateAcademicStatsUseCase` sin ningún import `android.*`, `androidx.*` ni `data.*`.
  - En Fase 3 se desacopló el cálculo puro de matrices (`BarcodeMatrix`), tiempos de recordatorio (`ReminderTimeCalculator`) y resolución de estados de permiso (`PermissionUtils.resolvePermissionState`) respecto a `Bitmap`/`Context`.
  - En `app/build.gradle.kts` se añadió `it.jvmArgs("-Dnet.bytebuddy.experimental=true")` en `testOptions.unitTests.all`.

---

## 6. Fases 3 y 4 — Aislamiento multi-cuenta local y guardas `SecurityException`-free en Android 13+

- **Problema detectado**:
  1. Al registrar o cambiar de cuenta local en el mismo dispositivo, una lectura global de perfil en `StudentProfileDao` podía exponer la credencial del usuario anterior, mientras que los tests existentes de Fase 2 usaban un constructor de 2 argumentos en `CredentialRepositoryImpl`.
  2. En Android 13+ (API 33+), lanzar captura de cámara o notificaciones sin validar permisos `CAMERA` y `POST_NOTIFICATIONS` en tiempo de ejecución o tras revocación en Ajustes puede arrojar `SecurityException`.
- **Solución aplicada**:
  - `UserPreferencesDataStore` incorporó `LOCAL_ACCOUNTS` para aislar múltiples cuentas locales (con compatibilidad hacia claves heredadas) y `CredentialRepositoryImpl` observa al usuario autenticado mediante `flatMapLatest` + `studentProfileDao.observeByUserId(userId)`, manteniendo un constructor `@VisibleForTesting` de 2 parámetros para no romper pruebas de Fase 2.
  - `PermissionUtils` resuelve estados (`GRANTED`, `RATIONALE_REQUIRED`, `PERMANENTLY_DENIED`, `NOT_REQUESTED`) y construye `Settings.ACTION_APPLICATION_DETAILS_SETTINGS`; `NotificationHelper` y `CameraCaptureDialog` protegen toda invocación sensible con comprobación previa y `try/catch (SecurityException)` junto a `PermissionRationaleDialog` en UI.

---

## 7. Fase 5 — Escalado por densidad en Canvas, cancelación de `barcodeJob`, paridad de `SavedStateHandle` y caché incremental de KSP

- **Problema detectado**:
  1. En `AcademicScreen.kt` (`SemesterGpaCanvasChart` y `AcademicDistributionCanvasChart`), los rellenos y trazos del `Canvas` usaban literales crudos en píxeles (`36f`, `42f`, `24f`, `22f`), lo que reduce visualmente márgenes y barras en pantallas de alta densidad (`xhdpi`/`xxhdpi`).
  2. En `CredentialViewModel.kt`, `generateBarcodes(boleta)` lanzaba una corrutina sin referencia de `Job`, permitiendo que una generación lenta previa sobrescribiera códigos ante cambios rápidos de `boleta` o limpieza a cadena vacía.
  3. `CredentialViewModelTest.kt` carecía de prueba explícita de restauración de `SavedStateHandle` equivalente a `AuthViewModelTest` y `AcademicViewModelTest`, y de verificación de cancelación de `barcodeJob`.
  4. Al ejecutar `./gradlew.bat testDebugUnitTest --rerun-tasks` sin `clean`, la caché incremental de KSP podía reportar faltantes de stubs generados (`_com_upigo_app_di_DatabaseModule.java`).
- **Solución aplicada**:
  - Se convirtieron todas las medidas de `SemesterGpaCanvasChart` y `AcademicDistributionCanvasChart` dentro de `DrawScope` a `.dp.toPx()` para escalar de manera uniforme en cualquier densidad de pantalla.
  - En `CredentialViewModel.kt` se agregó `private var barcodeJob: Job? = null`, cancelando explícitamente cualquier trabajo previo al iniciar `generateBarcodes(boleta)` o al limpiar una boleta vacía.
  - En `CredentialViewModelTest.kt` se añadieron pruebas para la restauración completa de `SavedStateHandle` (`KEY_IS_FLIPPED`, `KEY_IS_EDITING`, `KEY_FULL_NAME`, `KEY_BOLETA`, `KEY_EMAIL`, `KEY_CAREER`, `KEY_INSTITUTION`, `KEY_IS_IPN`) y para la cancelación de `barcodeJob` ante actualizaciones rápidas de `boleta`.
  - La verificación final de Fase 5 se ejecuta con `./gradlew.bat clean assembleDebug testDebugUnitTest --no-daemon --no-build-cache --no-configuration-cache --stacktrace`, garantizando compilación y pruebas deterministas desde cero.
