# UPIGo ProGuard / R8 Rules (used only if minification is enabled; R2 keeps release unminified & unsigned)

# Preserve generic signatures and annotations for Firestore DTOs & Hilt/Room
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Preserve @Keep annotated classes/members
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclasseswithmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}

# Room entities, DAOs, and TypeConverters
-keep class com.upigo.app.data.local.entity.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }

# Firebase Firestore DTOs (reflection-based deserialization via toObject)
-keepclassmembers class com.upigo.app.data.remote.dto.** {
    public <init>(...);
    <fields>;
    <methods>;
}

# WorkManager & HiltWorker
-keepclassmembers class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# ZXing
-keep class com.google.zxing.** { *; }
