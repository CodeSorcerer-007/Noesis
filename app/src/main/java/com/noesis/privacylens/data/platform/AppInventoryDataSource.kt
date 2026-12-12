package com.noesis.privacylens.data.platform

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.net.toUri
import com.noesis.privacylens.BuildConfig
import com.noesis.privacylens.domain.logic.KnownPermissionDescriptor
import com.noesis.privacylens.domain.logic.PermissionCatalog
import com.noesis.privacylens.domain.model.AppPermissionInfo
import com.noesis.privacylens.domain.model.CheckStatus
import com.noesis.privacylens.domain.model.InstalledAppSummary
import com.noesis.privacylens.domain.model.PermissionGrantState
import com.noesis.privacylens.domain.model.PermissionProtectionType
import com.noesis.privacylens.domain.model.SettingsDestination
import com.noesis.privacylens.domain.model.SpecialAccessStatus
import com.noesis.privacylens.domain.model.SpecialAccessType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppInventoryDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private data class CachedPermMeta(
        val protectionType: PermissionProtectionType,
        val descriptor: KnownPermissionDescriptor
    )
    val hasBroadVisibility: Boolean
        get() = BuildConfig.BROAD_PACKAGE_VISIBILITY

    val visibilityScopeLabel: String
        get() = if (hasBroadVisibility) {
            "Apps visible to Privacy Lens (Full device inventory)"
        } else {
            "Apps visible to Privacy Lens (Play-scoped visibility)"
        }

    suspend fun loadVisibleApps(): List<InstalledAppSummary> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val packages = getInstalledPackagesCompat(pm)
        val enabledAccessibilityPkgs = readEnabledAccessibilityPackages()
        val declaredAccessibilityPkgs = queryServicePackages(pm, "android.accessibilityservice.AccessibilityService")
        val declaredNotifListenerPkgs = queryServicePackages(pm, "android.service.notification.NotificationListenerService")
        val enabledNotifListenerState = readEnabledNotificationListenerPackages()
        val activeAdminPkgs = readActiveDeviceAdminPackages()
        val defaultRolesByPkg = readDefaultRolesByPackage(pm)
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val permMetaCache = HashMap<String, CachedPermMeta>(256)

        packages.mapNotNull { pkgInfo ->
            val appInfo = pkgInfo.applicationInfo ?: return@mapNotNull null
            val packageName = pkgInfo.packageName
            val appName = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(packageName)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

            val permissionMap = parsePermissions(pm, pkgInfo, permMetaCache)
            val specialAccesses = buildSpecialAccessStatuses(
                packageName = packageName,
                declaredPermNames = permissionMap.map { it.name }.toSet(),
                enabledAccessibilityPkgs = enabledAccessibilityPkgs,
                declaredAccessibilityPkgs = declaredAccessibilityPkgs,
                declaredNotifListenerPkgs = declaredNotifListenerPkgs,
                enabledNotifListenerState = enabledNotifListenerState,
                activeAdminPkgs = activeAdminPkgs,
                defaultRoles = defaultRolesByPkg[packageName].orEmpty(),
                powerManager = powerManager,
                pm = pm
            )

            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }

            InstalledAppSummary(
                packageName = packageName,
                appName = appName,
                versionName = pkgInfo.versionName,
                versionCode = versionCode,
                targetSdk = appInfo.targetSdkVersion,
                isSystemApp = isSystem,
                isEnabled = appInfo.enabled,
                installerPackage = readInstallerPackage(pm, packageName),
                firstInstallTimeMillis = pkgInfo.firstInstallTime.takeIf { it > 0L },
                lastUpdateTimeMillis = pkgInfo.lastUpdateTime.takeIf { it > 0L },
                uid = appInfo.uid,
                permissions = permissionMap,
                specialAccesses = specialAccesses,
                requestedPermissionCount = permissionMap.size,
                grantedSensitivePermissionCount = permissionMap.count {
                    it.isSensitive && it.grantState == PermissionGrantState.ALLOWED
                },
                verifiedSpecialAccessCount = specialAccesses.count {
                    it.verifiedByPublicApi && it.checkStatus == CheckStatus.ALLOWED
                },
                hasBackgroundLocationGranted = permissionMap.any {
                    it.name == "android.permission.ACCESS_BACKGROUND_LOCATION" &&
                        it.grantState == PermissionGrantState.ALLOWED
                }
            )
        }.sortedBy { it.appName.lowercase() }
    }

    private fun getInstalledPackagesCompat(pm: PackageManager): List<PackageInfo> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        }
    }.getOrDefault(emptyList())

    private fun parsePermissions(
        pm: PackageManager,
        pkgInfo: PackageInfo,
        permMetaCache: MutableMap<String, CachedPermMeta>
    ): List<AppPermissionInfo> {
        val names = pkgInfo.requestedPermissions ?: return emptyList()
        val flags = pkgInfo.requestedPermissionsFlags

        val rawGrantedByName = HashMap<String, Boolean>(names.size)
        names.forEachIndexed { idx, permName ->
            val granted = flags != null && idx < flags.size &&
                (flags[idx] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            rawGrantedByName[permName] = granted
        }

        val bgLocGranted = rawGrantedByName["android.permission.ACCESS_BACKGROUND_LOCATION"] == true
        val fineGranted = rawGrantedByName["android.permission.ACCESS_FINE_LOCATION"] == true
        val coarseGranted = rawGrantedByName["android.permission.ACCESS_COARSE_LOCATION"] == true
        val selectedMediaGranted = rawGrantedByName["android.permission.READ_MEDIA_VISUAL_USER_SELECTED"] == true
        val imagesGranted = rawGrantedByName["android.permission.READ_MEDIA_IMAGES"] == true
        val videoGranted = rawGrantedByName["android.permission.READ_MEDIA_VIDEO"] == true

        return names.mapIndexed { idx, permName ->
            val meta = permMetaCache.getOrPut(permName) {
                val permInfo = runCatching { pm.getPermissionInfo(permName, 0) }.getOrNull()
                val protectionType = classifyProtectionType(permName, permInfo)
                val fallbackLabel = runCatching { permInfo?.loadLabel(pm)?.toString() }.getOrNull()
                val fallbackDesc = runCatching { permInfo?.loadDescription(pm)?.toString() }.getOrNull()
                CachedPermMeta(
                    protectionType = protectionType,
                    descriptor = PermissionCatalog.describe(permName, fallbackLabel, fallbackDesc)
                )
            }
            val protectionType = meta.protectionType
            val descriptor = meta.descriptor

            val rawGranted = flags != null && idx < flags.size &&
                (flags[idx] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0

            val grantState = when {
                permName == "android.permission.POST_NOTIFICATIONS" && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ->
                    PermissionGrantState.UNSUPPORTED
                protectionType == PermissionProtectionType.SPECIAL_ACCESS -> PermissionGrantState.UNKNOWN
                else -> if (rawGranted) PermissionGrantState.ALLOWED else PermissionGrantState.DENIED
            }

            val scopeLabel = resolveScopeLabel(
                permName = permName,
                grantState = grantState,
                bgLocGranted = bgLocGranted,
                fineGranted = fineGranted,
                coarseGranted = coarseGranted,
                selectedMediaGranted = selectedMediaGranted,
                imagesGranted = imagesGranted,
                videoGranted = videoGranted
            )

            AppPermissionInfo(
                name = permName,
                humanName = descriptor.humanName,
                plainExplanation = descriptor.plainExplanation,
                category = descriptor.category,
                protectionType = protectionType,
                grantState = grantState,
                scopeLabel = scopeLabel,
                versionCaveat = descriptor.versionCaveat,
                isSensitive = protectionType == PermissionProtectionType.RUNTIME_DANGEROUS ||
                    protectionType == PermissionProtectionType.SPECIAL_ACCESS,
                isBackgroundCapable = descriptor.isBackgroundCapable
            )
        }
    }

    private fun classifyProtectionType(permName: String, info: PermissionInfo?): PermissionProtectionType {
        if (permName in SPECIAL_ACCESS_PERMISSION_NAMES) {
            return PermissionProtectionType.SPECIAL_ACCESS
        }
        if (info == null) return PermissionProtectionType.OTHER
        val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.protection
        } else {
            @Suppress("DEPRECATION")
            info.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.protectionFlags
        } else {
            @Suppress("DEPRECATION")
            info.protectionLevel and PermissionInfo.PROTECTION_MASK_FLAGS
        }
        val isSignatureOrPrivileged = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            base == PermissionInfo.PROTECTION_SIGNATURE ||
                (flags and PermissionInfo.PROTECTION_FLAG_PRIVILEGED) != 0
        } else {
            @Suppress("DEPRECATION")
            (base == PermissionInfo.PROTECTION_SIGNATURE || base == PermissionInfo.PROTECTION_SIGNATURE_OR_SYSTEM)
        }
        return when {
            (flags and PermissionInfo.PROTECTION_FLAG_APPOP) != 0 -> PermissionProtectionType.SPECIAL_ACCESS
            base == PermissionInfo.PROTECTION_DANGEROUS -> PermissionProtectionType.RUNTIME_DANGEROUS
            isSignatureOrPrivileged -> PermissionProtectionType.SIGNATURE_OR_SYSTEM
            base == PermissionInfo.PROTECTION_NORMAL -> PermissionProtectionType.NORMAL
            else -> PermissionProtectionType.OTHER
        }
    }

    private fun resolveScopeLabel(
        permName: String,
        grantState: PermissionGrantState,
        bgLocGranted: Boolean,
        fineGranted: Boolean,
        coarseGranted: Boolean,
        selectedMediaGranted: Boolean,
        imagesGranted: Boolean,
        videoGranted: Boolean
    ): String? {
        if (permName == "android.permission.POST_NOTIFICATIONS" && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return "Managed in app notification settings (API < 33)"
        }
        if (grantState == PermissionGrantState.UNKNOWN) {
            return "Special access state is shown in Special Access section"
        }
        if (grantState != PermissionGrantState.ALLOWED) return null
        return when (permName) {
            "android.permission.ACCESS_BACKGROUND_LOCATION" -> "Always / Background"
            "android.permission.ACCESS_FINE_LOCATION" ->
                if (bgLocGranted) "Precise · Always / Background" else "Precise · While in use"
            "android.permission.ACCESS_COARSE_LOCATION" ->
                if (bgLocGranted) "Approximate · Always" else if (!fineGranted) "Approximate · While in use" else "Approximate (covered by Precise)"
            "android.permission.READ_MEDIA_VISUAL_USER_SELECTED" ->
                if (!imagesGranted && !videoGranted) "Selected photos & videos only" else "Full media + user-selected"
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO" ->
                if (selectedMediaGranted) "Full library (or user-selected on API 34+)" else "Allowed"
            else -> null
        }
    }

    private fun buildSpecialAccessStatuses(
        packageName: String,
        declaredPermNames: Set<String>,
        enabledAccessibilityPkgs: Set<String>,
        declaredAccessibilityPkgs: Set<String>,
        declaredNotifListenerPkgs: Set<String>,
        enabledNotifListenerState: Set<String>?,
        activeAdminPkgs: Set<String>,
        defaultRoles: List<String>,
        powerManager: PowerManager?,
        pm: PackageManager
    ): List<SpecialAccessStatus> {
        val list = mutableListOf<SpecialAccessStatus>()
        val isSelf = packageName == context.packageName

        // 1. Accessibility Service (publicly verifiable)
        if (packageName in enabledAccessibilityPkgs || packageName in declaredAccessibilityPkgs) {
            val enabled = packageName in enabledAccessibilityPkgs
            list += SpecialAccessStatus(
                type = SpecialAccessType.ACCESSIBILITY_SERVICE,
                label = "Accessibility service",
                description = "Can inspect on-screen UI content and perform interaction gestures on your behalf.",
                checkStatus = if (enabled) CheckStatus.ALLOWED else CheckStatus.DENIED,
                isDeclaredOrCapable = true,
                verifiedByPublicApi = true,
                sourceNote = "AccessibilityManager.getEnabledAccessibilityServiceList",
                settingsDestination = SettingsDestination.AccessibilitySettings
            )
        }

        // 2. Notification Listener
        val isEnabledListener = enabledNotifListenerState?.contains(packageName) == true
        if (packageName in declaredNotifListenerPkgs || isEnabledListener) {
            val (status, verified, source) = when {
                enabledNotifListenerState != null -> Triple(
                    if (isEnabledListener) CheckStatus.ALLOWED else CheckStatus.DENIED,
                    true,
                    "Settings.Secure (enabled_notification_listeners)"
                )
                else -> Triple(
                    CheckStatus.UNKNOWN,
                    false,
                    "Declared service; OS restricts reading enabled list"
                )
            }
            list += SpecialAccessStatus(
                type = SpecialAccessType.NOTIFICATION_LISTENER,
                label = "Notification listener",
                description = "Can read notifications posted by other apps, including message previews.",
                checkStatus = status,
                isDeclaredOrCapable = true,
                verifiedByPublicApi = verified,
                sourceNote = source,
                settingsDestination = SettingsDestination.NotificationListenerSettings
            )
        }

        // 3. Usage Access
        if ("android.permission.PACKAGE_USAGE_STATS" in declaredPermNames) {
            val selfAllowed = if (isSelf) checkSelfUsageAccess() else null
            list += SpecialAccessStatus(
                type = SpecialAccessType.USAGE_ACCESS,
                label = "Usage access",
                description = "Can query app launch counts, screen-time totals, and supported network byte statistics.",
                checkStatus = when (selfAllowed) {
                    true -> CheckStatus.ALLOWED
                    false -> CheckStatus.DENIED
                    null -> CheckStatus.UNKNOWN
                },
                isDeclaredOrCapable = true,
                verifiedByPublicApi = isSelf,
                sourceNote = if (isSelf) "AppOpsManager (self check)" else "Declared; Android restricts verifying other apps",
                settingsDestination = SettingsDestination.UsageAccessSettings
            )
        }

        // 4. Display over other apps
        if ("android.permission.SYSTEM_ALERT_WINDOW" in declaredPermNames) {
            val selfAllowed = if (isSelf) runCatching { Settings.canDrawOverlays(context) }.getOrNull() else null
            list += SpecialAccessStatus(
                type = SpecialAccessType.DISPLAY_OVER_OTHER_APPS,
                label = "Display over other apps",
                description = "Can draw floating windows or overlays on top of other apps.",
                checkStatus = when (selfAllowed) {
                    true -> CheckStatus.ALLOWED
                    false -> CheckStatus.DENIED
                    null -> CheckStatus.UNKNOWN
                },
                isDeclaredOrCapable = true,
                verifiedByPublicApi = isSelf && selfAllowed != null,
                sourceNote = if (isSelf) "Settings.canDrawOverlays" else "Declared; Android restricts verifying other apps",
                settingsDestination = SettingsDestination.OverlaySettings(packageName)
            )
        }

        // 5. Modify system settings
        if ("android.permission.WRITE_SETTINGS" in declaredPermNames) {
            val selfAllowed = if (isSelf) runCatching { Settings.System.canWrite(context) }.getOrNull() else null
            list += SpecialAccessStatus(
                type = SpecialAccessType.MODIFY_SYSTEM_SETTINGS,
                label = "Modify system settings",
                description = "Can modify shared system settings such as display brightness or default audio.",
                checkStatus = when (selfAllowed) {
                    true -> CheckStatus.ALLOWED
                    false -> CheckStatus.DENIED
                    null -> CheckStatus.UNKNOWN
                },
                isDeclaredOrCapable = true,
                verifiedByPublicApi = isSelf && selfAllowed != null,
                sourceNote = if (isSelf) "Settings.System.canWrite" else "Declared; Android restricts verifying other apps",
                settingsDestination = SettingsDestination.WriteSettings(packageName)
            )
        }

        // 6. Install unknown apps
        if ("android.permission.REQUEST_INSTALL_PACKAGES" in declaredPermNames) {
            val selfAllowed = if (isSelf) runCatching { pm.canRequestPackageInstalls() }.getOrNull() else null
            list += SpecialAccessStatus(
                type = SpecialAccessType.INSTALL_UNKNOWN_APPS,
                label = "Install unknown apps",
                description = "Can prompt you to install APK files from outside an app store.",
                checkStatus = when (selfAllowed) {
                    true -> CheckStatus.ALLOWED
                    false -> CheckStatus.DENIED
                    null -> CheckStatus.UNKNOWN
                },
                isDeclaredOrCapable = true,
                verifiedByPublicApi = isSelf && selfAllowed != null,
                sourceNote = if (isSelf) "PackageManager.canRequestPackageInstalls" else "Declared; Android restricts verifying other apps",
                settingsDestination = SettingsDestination.UnknownAppsSettings(packageName)
            )
        }

        // 7. All files access
        if ("android.permission.MANAGE_EXTERNAL_STORAGE" in declaredPermNames) {
            val selfAllowed = if (isSelf && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching { Environment.isExternalStorageManager() }.getOrNull()
            } else null
            list += SpecialAccessStatus(
                type = SpecialAccessType.ALL_FILES_ACCESS,
                label = "All files access",
                description = "Can read and modify files across shared storage outside app-private folders.",
                checkStatus = when (selfAllowed) {
                    true -> CheckStatus.ALLOWED
                    false -> CheckStatus.DENIED
                    null -> CheckStatus.UNKNOWN
                },
                isDeclaredOrCapable = true,
                verifiedByPublicApi = isSelf && selfAllowed != null,
                sourceNote = if (isSelf && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    "Environment.isExternalStorageManager"
                } else {
                    "Declared; Android restricts verifying other apps"
                },
                settingsDestination = SettingsDestination.AllFilesAccessSettings(packageName)
            )
        }

        // 8. Full-screen intents (API 34+)
        if ("android.permission.USE_FULL_SCREEN_INTENT" in declaredPermNames) {
            val selfAllowed = if (isSelf && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val nm = context.getSystemService(NotificationManager::class.java)
                runCatching { nm?.canUseFullScreenIntent() }.getOrNull()
            } else null
            list += SpecialAccessStatus(
                type = SpecialAccessType.FULL_SCREEN_INTENT,
                label = "Full-screen intents",
                description = "Can launch a full-screen screen from a high-priority notification.",
                checkStatus = when (selfAllowed) {
                    true -> CheckStatus.ALLOWED
                    false -> CheckStatus.DENIED
                    null -> CheckStatus.UNKNOWN
                },
                isDeclaredOrCapable = true,
                verifiedByPublicApi = isSelf && selfAllowed != null,
                sourceNote = if (isSelf && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    "NotificationManager.canUseFullScreenIntent"
                } else {
                    "Declared permission; per-app toggle is in Settings"
                },
                settingsDestination = SettingsDestination.FullScreenIntentSettings(packageName)
            )
        }

        // 9. Exact alarm
        if ("android.permission.SCHEDULE_EXACT_ALARM" in declaredPermNames) {
            val selfAllowed = if (isSelf && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val am = context.getSystemService(AlarmManager::class.java)
                runCatching { am?.canScheduleExactAlarms() }.getOrNull()
            } else null
            list += SpecialAccessStatus(
                type = SpecialAccessType.EXACT_ALARM,
                label = "Exact alarms",
                description = "Can schedule wake-ups at exact clock times.",
                checkStatus = when (selfAllowed) {
                    true -> CheckStatus.ALLOWED
                    false -> CheckStatus.DENIED
                    null -> CheckStatus.UNKNOWN
                },
                isDeclaredOrCapable = true,
                verifiedByPublicApi = isSelf && selfAllowed != null,
                sourceNote = if (isSelf && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    "AlarmManager.canScheduleExactAlarms"
                } else {
                    "Declared; exact alarm grant is per-app in Settings"
                },
                settingsDestination = SettingsDestination.ExactAlarmSettings(packageName)
            )
        }

        // 10. Battery optimization exemption (PowerManager public API)
        val batteryExempt = runCatching { powerManager?.isIgnoringBatteryOptimizations(packageName) }.getOrNull()
        if (batteryExempt == true) {
            list += SpecialAccessStatus(
                type = SpecialAccessType.BATTERY_OPTIMIZATION_EXEMPT,
                label = "Battery optimization exemption",
                description = "Exempt from standard Doze/App Standby restrictions; allowed to stay active more freely in the background.",
                checkStatus = CheckStatus.ALLOWED,
                isDeclaredOrCapable = true,
                verifiedByPublicApi = true,
                sourceNote = "PowerManager.isIgnoringBatteryOptimizations",
                settingsDestination = SettingsDestination.BatteryOptimizationSettings
            )
        }

        // 11. Device Admin
        if (packageName in activeAdminPkgs) {
            list += SpecialAccessStatus(
                type = SpecialAccessType.DEVICE_ADMIN,
                label = "Device administrator",
                description = "Active device admin component registered with DevicePolicyManager.",
                checkStatus = CheckStatus.ALLOWED,
                isDeclaredOrCapable = true,
                verifiedByPublicApi = true,
                sourceNote = "DevicePolicyManager.activeAdmins",
                settingsDestination = SettingsDestination.PrivacySettings
            )
        }

        // 12. Default app roles
        if (defaultRoles.isNotEmpty()) {
            list += SpecialAccessStatus(
                type = SpecialAccessType.DEFAULT_ROLE,
                label = "Default role (${defaultRoles.joinToString(", ")})",
                description = "Currently selected as the default handler for: ${defaultRoles.joinToString(", ")}.",
                checkStatus = CheckStatus.ALLOWED,
                isDeclaredOrCapable = true,
                verifiedByPublicApi = true,
                sourceNote = "PackageManager.resolveActivity",
                settingsDestination = SettingsDestination.DefaultAppsSettings
            )
        }

        return list
    }

    private fun checkSelfUsageAccess(): Boolean = UsageAndNetworkDataSource.checkSelfUsageAccess(context)

    private fun readEnabledAccessibilityPackages(): Set<String> {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return emptySet()
        return runCatching {
            am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .mapNotNull { it.resolveInfo?.serviceInfo?.packageName }
                .toSet()
        }.getOrDefault(emptySet())
    }

    private fun queryServicePackages(pm: PackageManager, action: String): Set<String> = runCatching {
        val intent = Intent(action)
        val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentServices(intent, 0)
        }
        services.mapNotNull { it.serviceInfo?.packageName }.toSet()
    }.getOrDefault(emptySet())

    private fun readEnabledNotificationListenerPackages(): Set<String>? = runCatching {
        val raw = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return@runCatching null
        raw.split(':')
            .mapNotNull { entry -> entry.substringBefore('/').takeIf { it.isNotBlank() } }
            .toSet()
    }.getOrNull()

    private fun readActiveDeviceAdminPackages(): Set<String> {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return emptySet()
        return runCatching {
            dpm.activeAdmins?.map { it.packageName }?.toSet().orEmpty()
        }.getOrDefault(emptySet())
    }

    private fun readDefaultRolesByPackage(pm: PackageManager): Map<String, List<String>> {
        val roles = mutableMapOf<String, MutableList<String>>()
        fun resolvePkg(intent: Intent): String? = runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            info?.activityInfo?.packageName?.takeIf { it != "android" && !it.startsWith("com.android.internal") }
        }.getOrNull()

        resolvePkg(Intent(Intent.ACTION_VIEW, "https://example.com".toUri()))?.let {
            roles.getOrPut(it) { mutableListOf() }.add("Browser")
        }
        resolvePkg(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))?.let {
            roles.getOrPut(it) { mutableListOf() }.add("Home")
        }
        resolvePkg(Intent(Intent.ACTION_DIAL))?.let {
            roles.getOrPut(it) { mutableListOf() }.add("Dialer")
        }
        resolvePkg(Intent(Intent.ACTION_SENDTO, "smsto:".toUri()))?.let {
            roles.getOrPut(it) { mutableListOf() }.add("SMS")
        }
        return roles
    }

    private fun readInstallerPackage(pm: PackageManager, packageName: String): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(packageName)
        }
    }.getOrNull()

    private companion object {
        val SPECIAL_ACCESS_PERMISSION_NAMES = setOf(
            "android.permission.SYSTEM_ALERT_WINDOW",
            "android.permission.WRITE_SETTINGS",
            "android.permission.REQUEST_INSTALL_PACKAGES",
            "android.permission.PACKAGE_USAGE_STATS",
            "android.permission.MANAGE_EXTERNAL_STORAGE",
            "android.permission.SCHEDULE_EXACT_ALARM",
            "android.permission.USE_FULL_SCREEN_INTENT"
        )
    }
}
