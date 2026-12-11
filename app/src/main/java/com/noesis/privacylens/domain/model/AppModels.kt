package com.noesis.privacylens.domain.model

enum class PermissionCategory(val label: String) {
    LOCATION("Location"),
    CAMERA("Camera"),
    MICROPHONE("Microphone"),
    PHOTOS_AND_VIDEOS("Photos & Videos"),
    FILES("Files & Storage"),
    CONTACTS("Contacts"),
    CALENDAR("Calendar"),
    PHONE("Phone & Call Log"),
    SMS("SMS & Messages"),
    NEARBY_DEVICES("Nearby Devices & Bluetooth"),
    NOTIFICATIONS("Notifications"),
    SENSORS_AND_ACTIVITY("Sensors & Physical Activity"),
    HEALTH("Health & Body Sensors"),
    OTHER("Other")
}

enum class PermissionProtectionType(val label: String) {
    RUNTIME_DANGEROUS("Runtime (sensitive)"),
    NORMAL("Normal"),
    SIGNATURE_OR_SYSTEM("Signature / System"),
    SPECIAL_ACCESS("Special access"),
    OTHER("Other")
}

enum class PermissionGrantState(val label: String) {
    ALLOWED("Allowed"),
    DENIED("Denied"),
    UNKNOWN("Unknown"),
    UNSUPPORTED("Unsupported")
}

data class AppPermissionInfo(
    val name: String,
    val humanName: String,
    val plainExplanation: String,
    val category: PermissionCategory,
    val protectionType: PermissionProtectionType,
    val grantState: PermissionGrantState,
    val scopeLabel: String? = null,
    val versionCaveat: String? = null,
    val isSensitive: Boolean,
    val isBackgroundCapable: Boolean
)

enum class SpecialAccessType(val label: String) {
    ACCESSIBILITY_SERVICE("Accessibility service"),
    NOTIFICATION_LISTENER("Notification listener"),
    USAGE_ACCESS("Usage access"),
    DISPLAY_OVER_OTHER_APPS("Display over other apps"),
    MODIFY_SYSTEM_SETTINGS("Modify system settings"),
    INSTALL_UNKNOWN_APPS("Install unknown apps"),
    ALL_FILES_ACCESS("All files access"),
    FULL_SCREEN_INTENT("Full-screen intents"),
    EXACT_ALARM("Exact alarms"),
    BATTERY_OPTIMIZATION_EXEMPT("Battery optimization exemption"),
    DEVICE_ADMIN("Device administrator"),
    DEFAULT_ROLE("Default app role")
}

data class SpecialAccessStatus(
    val type: SpecialAccessType,
    val label: String,
    val description: String,
    val checkStatus: CheckStatus,
    val isDeclaredOrCapable: Boolean,
    val verifiedByPublicApi: Boolean,
    val sourceNote: String,
    val settingsDestination: SettingsDestination
)

data class InstalledAppSummary(
    val packageName: String,
    val appName: String,
    val versionName: String?,
    val versionCode: Long,
    val targetSdk: Int,
    val isSystemApp: Boolean,
    val isEnabled: Boolean,
    val installerPackage: String?,
    val firstInstallTimeMillis: Long?,
    val lastUpdateTimeMillis: Long?,
    val uid: Int,
    val permissions: List<AppPermissionInfo>,
    val specialAccesses: List<SpecialAccessStatus>,
    val requestedPermissionCount: Int,
    val grantedSensitivePermissionCount: Int,
    val verifiedSpecialAccessCount: Int,
    val hasBackgroundLocationGranted: Boolean,
    val lastTimeUsedMillis: Long? = null,
    val totalForegroundTimeMillis: Long? = null,
    val wifiRxBytes: Long? = null,
    val wifiTxBytes: Long? = null,
    val mobileRxBytes: Long? = null,
    val mobileTxBytes: Long? = null
)
