package com.noesis.privacylens.data.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.noesis.privacylens.domain.model.SettingsDestination

data class SettingsLaunchResult(
    val launched: Boolean,
    val fallbackInstruction: String
)

object SettingsNavigator {

    fun open(context: Context, destination: SettingsDestination): SettingsLaunchResult {
        val candidates = buildCandidateIntents(destination)
        val pm = context.packageManager

        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching { intent.resolveActivity(pm) }.getOrNull()
            if (resolved != null) {
                val started = runCatching { context.startActivity(intent) }.isSuccess
                if (started) {
                    return SettingsLaunchResult(launched = true, fallbackInstruction = "")
                }
            }
        }

        return SettingsLaunchResult(
            launched = false,
            fallbackInstruction = fallbackDescription(destination)
        )
    }

    fun fallbackDescription(destination: SettingsDestination): String = when (destination) {
        is SettingsDestination.AppDetails ->
            "Open Android Settings -> Apps -> See all apps -> select the app."
        is SettingsDestination.AppPermissions ->
            "Open Android Settings -> Apps -> select the app -> Permissions."
        SettingsDestination.PermissionManager ->
            "Open Android Settings -> Privacy -> Permission manager."
        SettingsDestination.PrivacyDashboard ->
            "Open Android Settings -> Privacy -> Privacy dashboard."
        SettingsDestination.PrivacySettings ->
            "Open Android Settings -> Privacy."
        SettingsDestination.LocationSettings ->
            "Open Android Settings -> Location."
        SettingsDestination.UsageAccessSettings ->
            "Open Android Settings -> Apps -> Special app access -> Usage access."
        SettingsDestination.NotificationListenerSettings ->
            "Open Android Settings -> Apps -> Special app access -> Notification access."
        SettingsDestination.AccessibilitySettings ->
            "Open Android Settings -> Accessibility."
        is SettingsDestination.OverlaySettings ->
            "Open Android Settings -> Apps -> Special app access -> Display over other apps."
        is SettingsDestination.WriteSettings ->
            "Open Android Settings -> Apps -> Special app access -> Modify system settings."
        is SettingsDestination.UnknownAppsSettings ->
            "Open Android Settings -> Apps -> Special app access -> Install unknown apps."
        is SettingsDestination.AllFilesAccessSettings ->
            "Open Android Settings -> Apps -> Special app access -> All files access."
        is SettingsDestination.FullScreenIntentSettings ->
            "Open Android Settings -> Apps -> Special app access -> Full-screen notifications."
        is SettingsDestination.ExactAlarmSettings ->
            "Open Android Settings -> Apps -> Special app access -> Alarms & reminders."
        SettingsDestination.BatteryOptimizationSettings ->
            "Open Android Settings -> Apps -> Special app access -> Battery optimization (or App battery usage)."
        SettingsDestination.BatterySaverSettings ->
            "Open Android Settings -> Battery -> Battery Saver."
        SettingsDestination.WifiSettings ->
            "Open Android Settings -> Network & internet -> Internet / Wi-Fi."
        SettingsDestination.BluetoothSettings ->
            "Open Android Settings -> Connected devices -> Connection preferences -> Bluetooth."
        SettingsDestination.NfcSettings ->
            "Open Android Settings -> Connected devices -> Connection preferences -> NFC."
        SettingsDestination.AirplaneModeSettings ->
            "Open Android Settings -> Network & internet -> Airplane mode."
        SettingsDestination.DataSaverSettings ->
            "Open Android Settings -> Network & internet -> Data Saver."
        SettingsDestination.VpnSettings ->
            "Open Android Settings -> Network & internet -> VPN."
        SettingsDestination.DeveloperSettings ->
            "Open Android Settings -> System -> Developer options."
        SettingsDestination.DefaultAppsSettings ->
            "Open Android Settings -> Apps -> Default apps."
        SettingsDestination.WirelessSettings ->
            "Open Android Settings -> Network & internet -> Hotspot & tethering."
    }

    private fun buildCandidateIntents(destination: SettingsDestination): List<Intent> = when (destination) {
        is SettingsDestination.AppDetails -> listOf(
            packageIntent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, destination.packageName),
            Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)
        )
        is SettingsDestination.AppPermissions -> listOf(
            Intent("android.intent.action.MANAGE_APP_PERMISSIONS").apply {
                putExtra(Intent.EXTRA_PACKAGE_NAME, destination.packageName)
            },
            packageIntent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, destination.packageName)
        )
        SettingsDestination.PermissionManager -> listOf(
            Intent("android.intent.action.MANAGE_PERMISSIONS"),
            Intent(Settings.ACTION_PRIVACY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        SettingsDestination.PrivacyDashboard -> listOf(
            Intent("android.intent.action.REVIEW_PERMISSION_USAGE"),
            Intent(Settings.ACTION_PRIVACY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        SettingsDestination.PrivacySettings -> listOf(
            Intent(Settings.ACTION_PRIVACY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        SettingsDestination.LocationSettings -> listOf(
            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        )
        SettingsDestination.UsageAccessSettings -> listOf(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        )
        SettingsDestination.NotificationListenerSettings -> listOf(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        )
        SettingsDestination.AccessibilitySettings -> listOf(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        )
        is SettingsDestination.OverlaySettings -> listOfNotNull(
            destination.packageName?.let { packageIntent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, it) },
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        )
        is SettingsDestination.WriteSettings -> listOfNotNull(
            destination.packageName?.let { packageIntent(Settings.ACTION_MANAGE_WRITE_SETTINGS, it) },
            Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
        )
        is SettingsDestination.UnknownAppsSettings -> listOfNotNull(
            destination.packageName?.let { packageIntent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, it) },
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
        )
        is SettingsDestination.AllFilesAccessSettings -> buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                destination.packageName?.let {
                    add(packageIntent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, it))
                }
                add(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
            destination.packageName?.let { add(packageIntent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, it)) }
            add(Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS))
        }
        is SettingsDestination.FullScreenIntentSettings -> buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                destination.packageName?.let {
                    add(packageIntent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, it))
                }
            }
            destination.packageName?.let { add(packageIntent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, it)) }
            add(Intent(Settings.ACTION_PRIVACY_SETTINGS))
        }
        is SettingsDestination.ExactAlarmSettings -> buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                destination.packageName?.let {
                    add(packageIntent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, it))
                }
            }
            destination.packageName?.let { add(packageIntent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, it)) }
        }
        SettingsDestination.BatteryOptimizationSettings -> listOf(
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
        )
        SettingsDestination.BatterySaverSettings -> listOf(
            Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
            Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
        )
        SettingsDestination.WifiSettings -> listOf(
            Intent(Settings.ACTION_WIFI_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        )
        SettingsDestination.BluetoothSettings -> listOf(
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        )
        SettingsDestination.NfcSettings -> listOf(
            Intent(Settings.ACTION_NFC_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        )
        SettingsDestination.AirplaneModeSettings -> listOf(
            Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        )
        SettingsDestination.DataSaverSettings -> listOf(
            Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        )
        SettingsDestination.VpnSettings -> listOf(
            Intent(Settings.ACTION_VPN_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        )
        SettingsDestination.DeveloperSettings -> listOf(
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
        )
        SettingsDestination.DefaultAppsSettings -> listOf(
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)
        )
        SettingsDestination.WirelessSettings -> listOf(
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
    }

    private fun packageIntent(action: String, packageName: String): Intent =
        Intent(action, Uri.fromParts("package", packageName, null))
}
