package com.noesis.privacylens.domain.model

sealed interface SettingsDestination {
    data class AppDetails(val packageName: String) : SettingsDestination
    data class AppPermissions(val packageName: String) : SettingsDestination
    data object PermissionManager : SettingsDestination
    data object PrivacyDashboard : SettingsDestination
    data object PrivacySettings : SettingsDestination
    data object LocationSettings : SettingsDestination
    data object UsageAccessSettings : SettingsDestination
    data object NotificationListenerSettings : SettingsDestination
    data object AccessibilitySettings : SettingsDestination
    data class OverlaySettings(val packageName: String? = null) : SettingsDestination
    data class WriteSettings(val packageName: String? = null) : SettingsDestination
    data class UnknownAppsSettings(val packageName: String? = null) : SettingsDestination
    data class AllFilesAccessSettings(val packageName: String? = null) : SettingsDestination
    data class FullScreenIntentSettings(val packageName: String? = null) : SettingsDestination
    data class ExactAlarmSettings(val packageName: String? = null) : SettingsDestination
    data object BatteryOptimizationSettings : SettingsDestination
    data object BatterySaverSettings : SettingsDestination
    data object WifiSettings : SettingsDestination
    data object BluetoothSettings : SettingsDestination
    data object NfcSettings : SettingsDestination
    data object AirplaneModeSettings : SettingsDestination
    data object DataSaverSettings : SettingsDestination
    data object VpnSettings : SettingsDestination
    data object DeveloperSettings : SettingsDestination
    data object DefaultAppsSettings : SettingsDestination
    data object WirelessSettings : SettingsDestination
}

enum class RetentionPolicy(val days: Int, val label: String) {
    OFF(0, "Off"),
    DAYS_7(7, "7 days"),
    DAYS_30(30, "30 days"),
    DAYS_90(90, "90 days"),
    UNTIL_DELETED(-1, "Until deleted");

    companion object {
        fun fromDays(days: Int): RetentionPolicy =
            entries.firstOrNull { it.days == days } ?: DAYS_30
    }
}

enum class ThemePreference(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}

data class UserPreferences(
    val hasSeenOnboarding: Boolean = false,
    val snapshotsEnabled: Boolean = false,
    val retentionPolicy: RetentionPolicy = RetentionPolicy.DAYS_30,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val lastRefreshMillis: Long? = null
)

data class SnapshotSummary(
    val id: Long,
    val capturedAtMillis: Long,
    val visibleAppsCount: Int,
    val sensitiveAppsCount: Int,
    val verifiedSpecialAccessCount: Int,
    val visibilityScopeLabel: String,
    val sourceLabel: String = "Privacy Lens snapshot (local)"
)

data class AppAuditNote(
    val packageName: String,
    val note: String,
    val updatedAtMillis: Long
)
