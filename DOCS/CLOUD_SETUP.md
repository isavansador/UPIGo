# Configuración de Firebase Cloud para UPIGo (`google-services.json`)

UPIGo está diseñada bajo un enfoque **Offline-First con encapsulación segura**: si el archivo `app/google-services.json` no está presente, la aplicación compila sin errores y opera completamente en **Modo Local** (autenticación local con hash SHA-256 en DataStore y almacenamiento local en Room/archivos internos).

Cuando desees habilitar autenticación en la nube, respaldo en Cloud Firestore y subida de fotografías a Firebase Storage, sigue estos **5 pasos**.

---

## Paso 1: Crear el proyecto en Firebase y registrar la app Android

1. Ingresa a la [Consola de Firebase](https://console.firebase.google.com/) y crea un nuevo proyecto (o selecciona uno existente).
2. En la página principal del proyecto, haz clic en el ícono de **Android** para registrar una nueva aplicación.
3. Ingresa exactamente el identificador de aplicación configurado en `app/build.gradle.kts`:
   - **Nombre del paquete de Android (`applicationId`)**: `com.upigo.app`
   - **Sobrenombre de la app (opcional)**: `UPIGo`
   - **Certificado de firma de depuración SHA-1 (opcional)**: solo es necesario si en el futuro habilitas proveedores OAuth adicionales; para Email/Contraseña no es obligatorio.
4. Haz clic en **Registrar app**.

---

## Paso 2: Habilitar Firebase Authentication (Correo y Contraseña)

1. En el menú lateral de la Consola de Firebase, ve a **Compilación (Build) → Authentication**.
2. Haz clic en **Comenzar (Get started)**.
3. En la pestaña **Método de acceso (Sign-in method)**, selecciona **Correo electrónico/contraseña (Email/Password)**.
4. Activa el interruptor **Habilitar** (deja deshabilitado *Vínculo por correo sin contraseña*) y guarda los cambios.

> Nota de implementación: `FirebaseAuthDataSource` utiliza `signInWithEmailAndPassword(...)` y `createUserWithEmailAndPassword(...)` junto con `userProfileChangeRequest { displayName = fullName }`.

---

## Paso 3: Habilitar Cloud Firestore y aplicar reglas por usuario

1. En el menú lateral, ve a **Compilación → Firestore Database** y haz clic en **Crear base de datos**.
2. Selecciona una ubicación cercana y comienza en **Modo de producción**.
3. En la pestaña **Reglas (Rules)**, configura reglas que restrinjan lectura y escritura exclusivamente al dueño autenticado (`request.auth.uid == userId`) sobre las subcolecciones exactas usadas por `FirestoreSyncDataSource`:
   - `users/{userId}/profiles/{profileId}`
   - `users/{userId}/schedules/{scheduleId}`
   - `users/{userId}/exams/{examId}`
   - `users/{userId}/tasks/{taskId}`
   - `users/{userId}/academic_records/{recordId}`

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId} {
      allow read, write: if request.auth != null && request.auth.uid == userId;

      match /profiles/{docId} {
        allow read, delete: if request.auth != null && request.auth.uid == userId;
        allow create, update: if request.auth != null && request.auth.uid == userId
          && request.resource.data.updatedAt is int
          && request.resource.data.isDeleted is bool;
      }
      match /schedules/{docId} {
        allow read, delete: if request.auth != null && request.auth.uid == userId;
        allow create, update: if request.auth != null && request.auth.uid == userId
          && request.resource.data.updatedAt is int
          && request.resource.data.isDeleted is bool;
      }
      match /exams/{docId} {
        allow read, delete: if request.auth != null && request.auth.uid == userId;
        allow create, update: if request.auth != null && request.auth.uid == userId
          && request.resource.data.updatedAt is int
          && request.resource.data.isDeleted is bool;
      }
      match /tasks/{docId} {
        allow read, delete: if request.auth != null && request.auth.uid == userId;
        allow create, update: if request.auth != null && request.auth.uid == userId
          && request.resource.data.updatedAt is int
          && request.resource.data.isDeleted is bool;
      }
      match /academic_records/{docId} {
        allow read, delete: if request.auth != null && request.auth.uid == userId;
        allow create, update: if request.auth != null && request.auth.uid == userId
          && request.resource.data.updatedAt is int
          && request.resource.data.isDeleted is bool;
      }
    }
  }
}
```

> Nota: Cada documento sincronizado por `FirestoreSyncDataSource` incluye los campos `updatedAt` (milisegundos epoch para política Last-Write-Wins) e `isDeleted` (para propagar borrados lógicos).

---

## Paso 4: Habilitar Firebase Storage y configurar reglas de medios

1. En el menú lateral, ve a **Compilación → Storage** y haz clic en **Comenzar**.
2. En la pestaña **Reglas (Rules)**, protege las rutas exactas generadas por `SyncCoordinator` y `FirebaseStorageMediaDataSource` (`users/{userId}/{category}/{itemId}.jpg`):
   - `users/{userId}/avatars/{fileName}` (`{profileId}_avatar.jpg`)
   - `users/{userId}/credentials/{fileName}` (`{profileId}_front.jpg` y `{profileId}_back.jpg`)
   - `users/{userId}/task_notes/{fileName}` (`{taskId}.jpg`)

```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    match /users/{userId}/{category}/{fileName} {
      allow read, delete: if request.auth != null
        && request.auth.uid == userId
        && category in ['avatars', 'credentials', 'task_notes'];
      allow create, update: if request.auth != null
        && request.auth.uid == userId
        && category in ['avatars', 'credentials', 'task_notes']
        && request.resource != null
        && request.resource.size < 5 * 1024 * 1024
        && request.resource.contentType.matches('image/.*');
    }
  }
}
```

---

## Paso 5: Colocar `app/google-services.json` y recompilar

1. Descarga el archivo `google-services.json` desde **Configuración del proyecto → Tus apps** en la Consola de Firebase.
2. Copia el archivo exactamente en la raíz del módulo `:app`:
   ```text
   d:\isaac escuela\movil\app\google-services.json
   ```
   *(El archivo `.gitignore` ya excluye `google-services.json` para que tus credenciales no se suban accidentalmente al repositorio).*
3. Ejecuta una compilación limpia en modo debug:
   ```powershell
   .\gradlew.bat clean assembleDebug
   ```

### ¿Cómo cambia la aplicación automáticamente de Modo Local a Modo Cloud?

- **En tiempo de compilación (`app/build.gradle.kts`)**: El script verifica `if (file("google-services.json").exists())` para aplicar automáticamente el plugin `com.google.gms.google-services` (`4.4.4`) junto con Firebase BoM `34.6.0` (`firebase-auth`, `firebase-firestore`, `firebase-storage`).
- **En tiempo de ejecución (`FirebaseClientProvider.isCloudConfigured`)**: Evalúa `FirebaseApp.getApps(context).isNotEmpty()`. Al detectar la configuración válida:
  - `AuthRepositoryImpl` pasa automáticamente a autenticar y registrar cuentas contra `FirebaseAuthDataSource` (`isLocalMode = false`) y programa sincronización inicial.
  - `SyncCoordinator` deja de devolver `SyncOutcome.LocalOnly` y comienza a subir imágenes a Storage y sincronizar documentos con Firestore.
  - La UI actualiza automáticamente sus indicadores: desaparece `LocalModeNoticeCard` en `LoginScreen`, `ConnectivityBanner` muestra `"En línea"` / `"Modo Avión / Sin conexión"` en lugar de `"Modo Local"`, y `SettingsScreen` reporta `"Firebase Cloud configurado"`.
