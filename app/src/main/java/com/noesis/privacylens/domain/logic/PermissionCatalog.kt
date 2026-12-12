package com.noesis.privacylens.domain.logic

import com.noesis.privacylens.domain.model.PermissionCategory

data class KnownPermissionDescriptor(
    val humanName: String,
    val plainExplanation: String,
    val category: PermissionCategory,
    val isBackgroundCapable: Boolean = false,
    val versionCaveat: String? = null
)

object PermissionCatalog {

    private val knownPermissions: Map<String, KnownPermissionDescriptor> = mapOf(
        // Location
        "android.permission.ACCESS_FINE_LOCATION" to KnownPermissionDescriptor(
            humanName = "Precise location",
            plainExplanation = "Can read your exact GPS and Wi-Fi location.",
            category = PermissionCategory.LOCATION,
            versionCaveat = "On Android 10+, foreground-only unless Background location is also allowed. Android 12+ lets users choose Approximate instead."
        ),
        "android.permission.ACCESS_COARSE_LOCATION" to KnownPermissionDescriptor(
            humanName = "Approximate location",
            plainExplanation = "Can read your general area (within a few kilometers/blocks).",
            category = PermissionCategory.LOCATION,
            versionCaveat = "Foreground-only unless Background location is also granted."
        ),
        "android.permission.ACCESS_BACKGROUND_LOCATION" to KnownPermissionDescriptor(
            humanName = "Background location",
            plainExplanation = "Can access location even when the app is not open on screen, subject to Android's location controls.",
            category = PermissionCategory.LOCATION,
            isBackgroundCapable = true,
            versionCaveat = "Introduced in Android 10 (API 29). Android 11+ requires granting 'Allow all the time' in system Settings."
        ),

        // Camera & Microphone
        "android.permission.CAMERA" to KnownPermissionDescriptor(
            humanName = "Camera",
            plainExplanation = "Can take photos and record video using the device cameras.",
            category = PermissionCategory.CAMERA,
            versionCaveat = "Android 11+ removes unused grants automatically and supports one-time access. Android 12+ shows a status bar indicator while active."
        ),
        "android.permission.RECORD_AUDIO" to KnownPermissionDescriptor(
            humanName = "Microphone",
            plainExplanation = "Can record audio through the device microphone.",
            category = PermissionCategory.MICROPHONE,
            versionCaveat = "Android 12+ shows a status bar indicator while in use and provides a device-wide toggle on supported devices."
        ),

        // Photos & Videos
        "android.permission.READ_MEDIA_IMAGES" to KnownPermissionDescriptor(
            humanName = "Photos & images",
            plainExplanation = "Can read image files stored in shared media folders.",
            category = PermissionCategory.PHOTOS_AND_VIDEOS,
            versionCaveat = "Introduced in Android 13 (API 33). Android 14+ allows granting access to selected photos only."
        ),
        "android.permission.READ_MEDIA_VIDEO" to KnownPermissionDescriptor(
            humanName = "Videos",
            plainExplanation = "Can read video files stored in shared media folders.",
            category = PermissionCategory.PHOTOS_AND_VIDEOS,
            versionCaveat = "Introduced in Android 13 (API 33). Android 14+ allows granting access to selected videos only."
        ),
        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED" to KnownPermissionDescriptor(
            humanName = "Selected photos & videos",
            plainExplanation = "Allows temporary or partial access only to the specific photos/videos you picked.",
            category = PermissionCategory.PHOTOS_AND_VIDEOS,
            versionCaveat = "Introduced in Android 14 (API 34)."
        ),
        "android.permission.READ_MEDIA_AUDIO" to KnownPermissionDescriptor(
            humanName = "Music & audio files",
            plainExplanation = "Can read audio files stored in shared media folders.",
            category = PermissionCategory.FILES,
            versionCaveat = "Introduced in Android 13 (API 33)."
        ),

        // Files & Storage
        "android.permission.READ_EXTERNAL_STORAGE" to KnownPermissionDescriptor(
            humanName = "Read shared storage",
            plainExplanation = "Can read media and shared files on device storage (scope depends on Android version).",
            category = PermissionCategory.FILES,
            versionCaveat = "Replaced on Android 13+ by granular Photos/Videos/Audio permissions."
        ),
        "android.permission.WRITE_EXTERNAL_STORAGE" to KnownPermissionDescriptor(
            humanName = "Modify shared storage",
            plainExplanation = "Can create or change files in shared storage on older Android versions.",
            category = PermissionCategory.FILES,
            versionCaveat = "Scoped storage applies on Android 10+; largely has no effect on Android 11+ apps targeting modern SDKs."
        ),
        "android.permission.MANAGE_EXTERNAL_STORAGE" to KnownPermissionDescriptor(
            humanName = "All files access",
            plainExplanation = "Special access allowing broad read/write access across shared storage outside app-private folders.",
            category = PermissionCategory.FILES,
            isBackgroundCapable = true,
            versionCaveat = "Android 11+ (API 30) special access managed in Settings, not a normal runtime prompt."
        ),

        // Contacts & Calendar
        "android.permission.READ_CONTACTS" to KnownPermissionDescriptor(
            humanName = "Read contacts",
            plainExplanation = "Can read names, phone numbers, and details in your address book.",
            category = PermissionCategory.CONTACTS
        ),
        "android.permission.WRITE_CONTACTS" to KnownPermissionDescriptor(
            humanName = "Modify contacts",
            plainExplanation = "Can add, edit, or delete entries in your address book.",
            category = PermissionCategory.CONTACTS
        ),
        "android.permission.GET_ACCOUNTS" to KnownPermissionDescriptor(
            humanName = "Find accounts on device",
            plainExplanation = "Can see account identifiers registered on the device (subject to Android 8+ restrictions).",
            category = PermissionCategory.CONTACTS
        ),
        "android.permission.READ_CALENDAR" to KnownPermissionDescriptor(
            humanName = "Read calendar",
            plainExplanation = "Can read calendar events, times, and attendees.",
            category = PermissionCategory.CALENDAR
        ),
        "android.permission.WRITE_CALENDAR" to KnownPermissionDescriptor(
            humanName = "Modify calendar",
            plainExplanation = "Can create, edit, or remove calendar events.",
            category = PermissionCategory.CALENDAR
        ),

        // Phone & Call log
        "android.permission.READ_PHONE_STATE" to KnownPermissionDescriptor(
            humanName = "Read phone status",
            plainExplanation = "Can check cellular network state and ongoing call status.",
            category = PermissionCategory.PHONE,
            versionCaveat = "Android 10+ restricts hardware identifiers like IMEI/serial from ordinary apps."
        ),
        "android.permission.READ_PHONE_NUMBERS" to KnownPermissionDescriptor(
            humanName = "Read phone numbers",
            plainExplanation = "Can read phone numbers associated with SIM/lines on the device.",
            category = PermissionCategory.PHONE
        ),
        "android.permission.CALL_PHONE" to KnownPermissionDescriptor(
            humanName = "Place phone calls",
            plainExplanation = "Can initiate phone calls without going through the dialer confirm step.",
            category = PermissionCategory.PHONE
        ),
        "android.permission.READ_CALL_LOG" to KnownPermissionDescriptor(
            humanName = "Read call history",
            plainExplanation = "Can view incoming, outgoing, and missed call records.",
            category = PermissionCategory.PHONE
        ),
        "android.permission.WRITE_CALL_LOG" to KnownPermissionDescriptor(
            humanName = "Modify call history",
            plainExplanation = "Can add or delete entries in the call log.",
            category = PermissionCategory.PHONE
        ),
        "android.permission.ANSWER_PHONE_CALLS" to KnownPermissionDescriptor(
            humanName = "Answer phone calls",
            plainExplanation = "Can answer incoming calls programmatically.",
            category = PermissionCategory.PHONE
        ),

        // SMS
        "android.permission.READ_SMS" to KnownPermissionDescriptor(
            humanName = "Read SMS messages",
            plainExplanation = "Can read text messages stored on the device.",
            category = PermissionCategory.SMS
        ),
        "android.permission.SEND_SMS" to KnownPermissionDescriptor(
            humanName = "Send SMS messages",
            plainExplanation = "Can send text messages, which may incur carrier charges.",
            category = PermissionCategory.SMS
        ),
        "android.permission.RECEIVE_SMS" to KnownPermissionDescriptor(
            humanName = "Receive SMS messages",
            plainExplanation = "Can inspect incoming text messages as they arrive.",
            category = PermissionCategory.SMS,
            isBackgroundCapable = true
        ),

        // Nearby / Bluetooth
        "android.permission.BLUETOOTH_SCAN" to KnownPermissionDescriptor(
            humanName = "Scan nearby Bluetooth devices",
            plainExplanation = "Can discover nearby Bluetooth beacons and accessories.",
            category = PermissionCategory.NEARBY_DEVICES,
            versionCaveat = "Introduced in Android 12 (API 31) to separate Bluetooth scanning from location."
        ),
        "android.permission.BLUETOOTH_CONNECT" to KnownPermissionDescriptor(
            humanName = "Connect to Bluetooth devices",
            plainExplanation = "Can communicate with paired Bluetooth devices and read their names.",
            category = PermissionCategory.NEARBY_DEVICES,
            versionCaveat = "Introduced in Android 12 (API 31)."
        ),
        "android.permission.BLUETOOTH_ADVERTISE" to KnownPermissionDescriptor(
            humanName = "Advertise via Bluetooth",
            plainExplanation = "Can broadcast Bluetooth signals to nearby devices.",
            category = PermissionCategory.NEARBY_DEVICES
        ),
        "android.permission.NEARBY_WIFI_DEVICES" to KnownPermissionDescriptor(
            humanName = "Nearby Wi-Fi devices",
            plainExplanation = "Can discover and connect to nearby Wi-Fi Direct / Wi-Fi Aware devices.",
            category = PermissionCategory.NEARBY_DEVICES,
            versionCaveat = "Introduced in Android 13 (API 33)."
        ),

        // Notifications
        "android.permission.POST_NOTIFICATIONS" to KnownPermissionDescriptor(
            humanName = "Show notifications",
            plainExplanation = "Can post notifications to your notification shade.",
            category = PermissionCategory.NOTIFICATIONS,
            versionCaveat = "Runtime prompt introduced in Android 13 (API 33); managed per-app in system Settings on older releases."
        ),

        // Sensors & Physical Activity
        "android.permission.ACTIVITY_RECOGNITION" to KnownPermissionDescriptor(
            humanName = "Physical activity recognition",
            plainExplanation = "Can read motion classification such as walking, running, or driving.",
            category = PermissionCategory.SENSORS_AND_ACTIVITY,
            versionCaveat = "Introduced as a runtime permission in Android 10 (API 29)."
        ),
        "android.permission.BODY_SENSORS" to KnownPermissionDescriptor(
            humanName = "Body sensors",
            plainExplanation = "Can read data from body-worn sensors such as heart rate monitors.",
            category = PermissionCategory.HEALTH
        ),
        "android.permission.BODY_SENSORS_BACKGROUND" to KnownPermissionDescriptor(
            humanName = "Background body sensors",
            plainExplanation = "Can read body sensors when the app is not open on screen.",
            category = PermissionCategory.HEALTH,
            isBackgroundCapable = true
        ),

        // Special-access manifest markers & common normal permissions
        "android.permission.SYSTEM_ALERT_WINDOW" to KnownPermissionDescriptor(
            humanName = "Display over other apps",
            plainExplanation = "Special access allowing overlays or floating windows over other apps.",
            category = PermissionCategory.OTHER,
            isBackgroundCapable = true
        ),
        "android.permission.REQUEST_INSTALL_PACKAGES" to KnownPermissionDescriptor(
            humanName = "Install unknown apps",
            plainExplanation = "Allows prompting to install APK packages outside the default app store.",
            category = PermissionCategory.OTHER
        ),
        "android.permission.WRITE_SETTINGS" to KnownPermissionDescriptor(
            humanName = "Modify system settings",
            plainExplanation = "Special access to change shared device settings such as brightness or ringtones.",
            category = PermissionCategory.OTHER
        ),
        "android.permission.PACKAGE_USAGE_STATS" to KnownPermissionDescriptor(
            humanName = "Usage access",
            plainExplanation = "Special access to query app usage totals and supported network data totals.",
            category = PermissionCategory.OTHER,
            isBackgroundCapable = true
        ),
        "android.permission.SCHEDULE_EXACT_ALARM" to KnownPermissionDescriptor(
            humanName = "Schedule exact alarms",
            plainExplanation = "Can wake up at exact clock times for reminders or timers.",
            category = PermissionCategory.OTHER,
            isBackgroundCapable = true
        ),
        "android.permission.USE_FULL_SCREEN_INTENT" to KnownPermissionDescriptor(
            humanName = "Full-screen intents",
            plainExplanation = "Can launch a full-screen activity from a high-priority notification (e.g. alarms/calls).",
            category = PermissionCategory.NOTIFICATIONS
        ),
        "android.permission.INTERNET" to KnownPermissionDescriptor(
            humanName = "Full network access",
            plainExplanation = "Normal permission allowing network connections. Most connected apps declare this.",
            category = PermissionCategory.OTHER
        ),
        "android.permission.ACCESS_NETWORK_STATE" to KnownPermissionDescriptor(
            humanName = "View network connections",
            plainExplanation = "Normal permission allowing an app to check whether Wi-Fi or cellular is connected.",
            category = PermissionCategory.OTHER
        ),
        "android.permission.ACCESS_WIFI_STATE" to KnownPermissionDescriptor(
            humanName = "View Wi-Fi state",
            plainExplanation = "Normal permission allowing an app to check if Wi-Fi is enabled.",
            category = PermissionCategory.OTHER
        ),
        "android.permission.RECEIVE_BOOT_COMPLETED" to KnownPermissionDescriptor(
            humanName = "Run at startup",
            plainExplanation = "Normal permission allowing background initialization after the phone restarts.",
            category = PermissionCategory.OTHER,
            isBackgroundCapable = true
        ),
        "android.permission.QUERY_ALL_PACKAGES" to KnownPermissionDescriptor(
            humanName = "Query all installed packages",
            plainExplanation = "Normal permission on Android 11+ allowing the app to list all installed packages instead of only declared <queries> targets.",
            category = PermissionCategory.OTHER,
            versionCaveat = "Introduced in Android 11 (API 30); restricted by Google Play to permitted utility, launcher, security, and privacy audit apps."
        ),
        "android.permission.FOREGROUND_SERVICE" to KnownPermissionDescriptor(
            humanName = "Run foreground service",
            plainExplanation = "Normal permission allowing ongoing user-visible background work with a notification.",
            category = PermissionCategory.OTHER,
            isBackgroundCapable = true
        ),
        "android.permission.WAKE_LOCK" to KnownPermissionDescriptor(
            humanName = "Prevent phone from sleeping",
            plainExplanation = "Normal permission allowing the app to keep the CPU or screen awake while completing work.",
            category = PermissionCategory.OTHER,
            isBackgroundCapable = true
        ),
        "android.permission.USE_BIOMETRIC" to KnownPermissionDescriptor(
            humanName = "Use biometric hardware",
            plainExplanation = "Normal permission allowing the app to prompt Android's biometric authentication dialog.",
            category = PermissionCategory.OTHER
        ),
        "android.permission.READ_BASIC_PHONE_STATE" to KnownPermissionDescriptor(
            humanName = "Read basic cellular status",
            plainExplanation = "Allows reading basic cellular network generation/status on Android 13+ without reading the phone number.",
            category = PermissionCategory.PHONE,
            versionCaveat = "Introduced in Android 13 (API 33)."
        ),
        "android.permission.USE_EXACT_ALARM" to KnownPermissionDescriptor(
            humanName = "Use exact alarms",
            plainExplanation = "Allows alarms or calendar/clock apps to trigger at exact times without manual Settings toggle.",
            category = PermissionCategory.OTHER,
            isBackgroundCapable = true,
            versionCaveat = "Introduced in Android 13 (API 33)."
        )
    )

    fun describe(permissionName: String, fallbackLabel: String? = null, fallbackDescription: String? = null): KnownPermissionDescriptor {
        knownPermissions[permissionName]?.let { return it }

        val category = inferCategory(permissionName)
        val cleanName = fallbackLabel?.takeIf { it.isNotBlank() }
            ?: permissionName.substringAfterLast('.').lowercase().replace('_', ' ')
                .replaceFirstChar { it.uppercase() }
        val explanation = fallbackDescription?.takeIf { it.isNotBlank() }
            ?: "Declared Android or app-defined permission (${permissionName.substringAfterLast('.')})."

        return KnownPermissionDescriptor(
            humanName = cleanName,
            plainExplanation = explanation,
            category = category,
            isBackgroundCapable = permissionName.contains("BACKGROUND", ignoreCase = true)
        )
    }

    private fun inferCategory(name: String): PermissionCategory = when {
        name.contains("HEALTH", ignoreCase = true) || name.contains("BODY_SENSORS", ignoreCase = true) -> PermissionCategory.HEALTH
        name.contains("LOCATION", ignoreCase = true) -> PermissionCategory.LOCATION
        name.contains("CAMERA", ignoreCase = true) -> PermissionCategory.CAMERA
        name.contains("AUDIO", ignoreCase = true) && name.contains("RECORD", ignoreCase = true) -> PermissionCategory.MICROPHONE
        name.contains("MEDIA_IMAGES", ignoreCase = true) || name.contains("MEDIA_VIDEO", ignoreCase = true) -> PermissionCategory.PHOTOS_AND_VIDEOS
        name.contains("STORAGE", ignoreCase = true) || name.contains("FILES", ignoreCase = true) -> PermissionCategory.FILES
        name.contains("CONTACTS", ignoreCase = true) || name.contains("ACCOUNTS", ignoreCase = true) -> PermissionCategory.CONTACTS
        name.contains("CALENDAR", ignoreCase = true) -> PermissionCategory.CALENDAR
        name.contains("PHONE", ignoreCase = true) || name.contains("CALL", ignoreCase = true) || name.contains("VOICEMAIL", ignoreCase = true) -> PermissionCategory.PHONE
        name.contains("SMS", ignoreCase = true) || name.contains("MMS", ignoreCase = true) -> PermissionCategory.SMS
        name.contains("BLUETOOTH", ignoreCase = true) || name.contains("NEARBY", ignoreCase = true) || name.contains("UWB", ignoreCase = true) -> PermissionCategory.NEARBY_DEVICES
        name.contains("NOTIFICATION", ignoreCase = true) -> PermissionCategory.NOTIFICATIONS
        name.contains("ACTIVITY_RECOGNITION", ignoreCase = true) || name.contains("SENSOR", ignoreCase = true) -> PermissionCategory.SENSORS_AND_ACTIVITY
        else -> PermissionCategory.OTHER
    }
}
