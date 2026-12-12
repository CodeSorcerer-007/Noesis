package com.noesis.privacylens.domain.logic

import com.noesis.privacylens.domain.model.CheckStatus
import com.noesis.privacylens.domain.model.ControlStateKind
import com.noesis.privacylens.domain.model.DeviceControlItem
import com.noesis.privacylens.domain.model.InstalledAppSummary
import com.noesis.privacylens.domain.model.PermissionGrantState
import com.noesis.privacylens.domain.model.PrivacyReviewItem
import com.noesis.privacylens.domain.model.ReviewCategory
import com.noesis.privacylens.domain.model.SettingsDestination
import com.noesis.privacylens.domain.model.SpecialAccessType

object PrivacyReviewEngine {

    private const val RULE_VERSION = "1.0"

    fun evaluate(
        apps: List<InstalledAppSummary>,
        controls: List<DeviceControlItem>,
        usageAccessGranted: Boolean,
        observedAtMillis: Long
    ): List<PrivacyReviewItem> {
        val items = mutableListOf<PrivacyReviewItem>()

        // 1. App-level verified rules (never fabricate risk or accuse apps)
        for (app in apps) {
            if (app.hasBackgroundLocationGranted) {
                items += PrivacyReviewItem(
                    ruleId = "APP_BG_LOCATION",
                    ruleVersion = RULE_VERSION,
                    title = "${app.appName} holds background location",
                    category = ReviewCategory.NEEDS_REVIEW,
                    observedFact = "ACCESS_BACKGROUND_LOCATION is reported as Allowed by PackageManager.",
                    packageName = app.packageName,
                    appName = app.appName,
                    dataSource = "PackageManager.getPackageInfo",
                    observedAtMillis = observedAtMillis,
                    plainLanguageWhy = "Background location may allow location access when the app is not visible on screen, subject to Android's controls.",
                    whatToReview = "Check whether 'Allow only while using the app' is sufficient for how you use ${app.appName}.",
                    settingsDestination = SettingsDestination.AppPermissions(app.packageName),
                    confidenceLabel = "Verified by Android PackageManager"
                )
            }

            if (!app.isSystemApp) {
                val cameraAllowed = app.permissions.any {
                    it.name == "android.permission.CAMERA" && it.grantState == PermissionGrantState.ALLOWED
                }
                val micAllowed = app.permissions.any {
                    it.name == "android.permission.RECORD_AUDIO" && it.grantState == PermissionGrantState.ALLOWED
                }
                if (cameraAllowed || micAllowed) {
                    val sensors = listOfNotNull(
                        "Camera".takeIf { cameraAllowed },
                        "Microphone".takeIf { micAllowed }
                    ).joinToString(" and ")
                    items += PrivacyReviewItem(
                        ruleId = "APP_CAMERA_MIC_GRANT",
                        ruleVersion = RULE_VERSION,
                        title = "${app.appName} has $sensors permission",
                        category = ReviewCategory.NEEDS_REVIEW,
                        observedFact = "$sensors permission is granted (this does not prove active recording).",
                        packageName = app.packageName,
                        appName = app.appName,
                        dataSource = "PackageManager.getPackageInfo",
                        observedAtMillis = observedAtMillis,
                        plainLanguageWhy = "A granted permission allows access when Android permits it. Review occasionally so unused apps don't keep sensor access.",
                        whatToReview = "Confirm whether ${app.appName} still needs $sensors access or switch to 'Ask every time'.",
                        settingsDestination = SettingsDestination.AppPermissions(app.packageName),
                        confidenceLabel = "Verified permission state (not live usage)"
                    )
                }
            }

            for (special in app.specialAccesses) {
                when (special.checkStatus) {
                    CheckStatus.ALLOWED -> {
                        val shouldSurface = when (special.type) {
                            SpecialAccessType.ACCESSIBILITY_SERVICE,
                            SpecialAccessType.NOTIFICATION_LISTENER,
                            SpecialAccessType.DEVICE_ADMIN,
                            SpecialAccessType.DISPLAY_OVER_OTHER_APPS,
                            SpecialAccessType.ALL_FILES_ACCESS,
                            SpecialAccessType.INSTALL_UNKNOWN_APPS,
                            SpecialAccessType.USAGE_ACCESS -> true
                            SpecialAccessType.BATTERY_OPTIMIZATION_EXEMPT -> !app.isSystemApp
                            else -> false
                        }
                        if (shouldSurface) {
                            items += PrivacyReviewItem(
                                ruleId = "SPECIAL_${special.type.name}",
                                ruleVersion = RULE_VERSION,
                                title = "${app.appName} has ${special.label}",
                                category = ReviewCategory.NEEDS_REVIEW,
                                observedFact = "${special.label} is verified enabled (${special.sourceNote}).",
                                packageName = app.packageName,
                                appName = app.appName,
                                dataSource = special.sourceNote,
                                observedAtMillis = observedAtMillis,
                                plainLanguageWhy = special.description,
                                whatToReview = "Verify you intentionally enabled ${special.label} for ${app.appName}.",
                                settingsDestination = special.settingsDestination,
                                confidenceLabel = "Verified via Android public API"
                            )
                        }
                    }

                    CheckStatus.UNKNOWN, CheckStatus.NEEDS_REVIEW -> {
                        if (special.isDeclaredOrCapable && !app.isSystemApp) {
                            items += PrivacyReviewItem(
                                ruleId = "UNVERIFIED_${special.type.name}",
                                ruleVersion = RULE_VERSION,
                                title = "${app.appName} declares ${special.label}",
                                category = ReviewCategory.NOT_CHECKED,
                                observedFact = "Package declares capability, but Android does not expose whether this special access is enabled to third-party apps.",
                                packageName = app.packageName,
                                appName = app.appName,
                                dataSource = special.sourceNote,
                                observedAtMillis = observedAtMillis,
                                plainLanguageWhy = "${special.description} Because Android restricts reading this state for other apps, Privacy Lens cannot verify it automatically.",
                                whatToReview = "Open Android Settings to check whether ${special.label} is toggled on.",
                                settingsDestination = special.settingsDestination,
                                confidenceLabel = "Declared only; status not exposed by Android"
                            )
                        }
                    }

                    else -> Unit
                }
            }
        }

        // 2. Device-wide control checks
        val devOptions = controls.firstOrNull { it.id == "dev_options" || it.id == "usb_debugging" }
        if (devOptions != null && (devOptions.stateKind == ControlStateKind.ON || devOptions.stateKind == ControlStateKind.NEEDS_ACTION)) {
            items += PrivacyReviewItem(
                ruleId = "DEVICE_DEV_ADB",
                ruleVersion = RULE_VERSION,
                title = "${devOptions.title} is enabled",
                category = ReviewCategory.NEEDS_REVIEW,
                observedFact = "${devOptions.title}: ${devOptions.statusLabel} (${devOptions.detail}).",
                packageName = null,
                appName = null,
                dataSource = devOptions.sourceInfo.source,
                observedAtMillis = observedAtMillis,
                plainLanguageWhy = "When USB debugging or Developer Options stay enabled, connected computers authorized with an ADB key can inspect and debug the device.",
                whatToReview = "If you are not actively developing or testing, consider turning Developer Options off.",
                settingsDestination = devOptions.settingsDestination,
                confidenceLabel = "Verified via Settings.Global"
            )
        }

        // 3. Honest Not-Checked boundary disclosures
        if (!usageAccessGranted) {
            items += PrivacyReviewItem(
                ruleId = "BOUNDARY_USAGE_ACCESS",
                ruleVersion = RULE_VERSION,
                title = "App usage & network byte totals not checked",
                category = ReviewCategory.NOT_CHECKED,
                observedFact = "Usage Access is not granted to Privacy Lens.",
                packageName = null,
                appName = null,
                dataSource = "AppOpsManager.unsafeCheckOpNoThrow",
                observedAtMillis = observedAtMillis,
                plainLanguageWhy = "Android requires explicit Usage Access in Settings before any third-party app can read app usage statistics or supported per-app data totals.",
                whatToReview = "Grant Usage Access only if you want Activity & Data Usage statistics.",
                settingsDestination = SettingsDestination.UsageAccessSettings,
                confidenceLabel = "Requires optional user-granted access"
            )
        }

        // 4. Explicit Looks-Okay summary when verified inspectable triggers are absent
        if (items.none { it.category == ReviewCategory.NEEDS_REVIEW }) {
            items += PrivacyReviewItem(
                ruleId = "SUMMARY_NO_VERIFIED_FLAGS",
                ruleVersion = RULE_VERSION,
                title = "No enabled review triggers found in inspectable data",
                category = ReviewCategory.LOOKS_OKAY,
                observedFact = "Evaluated ${apps.size} visible apps and ${controls.size} device controls; no verified special-access or background-location rule triggered.",
                packageName = null,
                appName = null,
                dataSource = "PrivacyReviewEngine v$RULE_VERSION",
                observedAtMillis = observedAtMillis,
                plainLanguageWhy = "'Looks okay' means Privacy Lens found no enabled rule in the data Android exposes to it. It is not a malware scan or guarantee.",
                whatToReview = "Check 'Not checked' items and Android's built-in Privacy Dashboard for system-only telemetry.",
                settingsDestination = SettingsDestination.PrivacyDashboard,
                confidenceLabel = "Scoped to publicly inspectable APIs"
            )
        } else {
            val locationOn = controls.firstOrNull { it.id == "location" }
            if (locationOn != null && locationOn.stateKind == ControlStateKind.OFF) {
                items += PrivacyReviewItem(
                    ruleId = "DEVICE_LOCATION_OFF",
                    ruleVersion = RULE_VERSION,
                    title = "Device location services are off",
                    category = ReviewCategory.LOOKS_OKAY,
                    observedFact = "LocationManager reports location services disabled device-wide.",
                    packageName = null,
                    appName = null,
                    dataSource = locationOn.sourceInfo.source,
                    observedAtMillis = observedAtMillis,
                    plainLanguageWhy = "Apps cannot read location while device-wide location is off.",
                    whatToReview = "No action needed unless you expect maps or navigation to work.",
                    settingsDestination = SettingsDestination.LocationSettings,
                    confidenceLabel = "Verified via LocationManager"
                )
            }
        }

        return items.sortedWith(
            compareBy<PrivacyReviewItem> { it.category.ordinal }
                .thenBy { it.appName ?: "" }
                .thenBy { it.title }
        )
    }
}
