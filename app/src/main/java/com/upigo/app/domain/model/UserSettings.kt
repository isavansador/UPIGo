package com.upigo.app.domain.model

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}

data class UserSettings(
    val institutionName: String = "IPN - UPIICSA",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val reminderLeadMinutes: Int = 60,
    val lastSyncTimestamp: Long = 0L
)
