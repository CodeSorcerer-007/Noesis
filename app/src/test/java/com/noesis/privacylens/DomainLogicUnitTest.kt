package com.noesis.privacylens

import androidx.compose.ui.graphics.Color
import com.noesis.privacylens.data.local.CryptoManager
import com.noesis.privacylens.data.local.KeystoreAead
import com.noesis.privacylens.domain.logic.ExportRedactionOptions
import com.noesis.privacylens.domain.logic.PermissionCatalog
import com.noesis.privacylens.domain.logic.PermissionMatrixBuilder
import com.noesis.privacylens.domain.logic.PrivacyReviewEngine
import com.noesis.privacylens.domain.logic.ReportFormatter
import com.noesis.privacylens.ui.screens.formatDisambiguatedAppLabel
import com.noesis.privacylens.ui.screens.formatDocInlineCode
import com.noesis.privacylens.domain.model.AppPermissionInfo
import com.noesis.privacylens.domain.model.CheckStatus
import com.noesis.privacylens.domain.model.ControlStateKind
import com.noesis.privacylens.domain.model.DataSourceInfo
import com.noesis.privacylens.domain.model.DeviceControlItem
import com.noesis.privacylens.domain.model.DeviceProfile
import com.noesis.privacylens.domain.model.InstalledAppSummary
import com.noesis.privacylens.domain.model.MetricFreshness
import com.noesis.privacylens.domain.model.PermissionCategory
import com.noesis.privacylens.domain.model.PermissionGrantState
import com.noesis.privacylens.domain.model.PermissionProtectionType
import com.noesis.privacylens.domain.model.ReviewCategory
import com.noesis.privacylens.domain.model.SettingsDestination
import com.noesis.privacylens.domain.model.SpecialAccessStatus
import com.noesis.privacylens.domain.model.SpecialAccessType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainLogicUnitTest {

    @Test
    fun `permission catalog maps core and unknown permissions cleanly`() {
        val bgLoc = PermissionCatalog.describe("android.permission.ACCESS_BACKGROUND_LOCATION")
        assertEquals(PermissionCategory.LOCATION, bgLoc.category)
        assertTrue(bgLoc.isBackgroundCapable)

        val custom = PermissionCatalog.describe("com.vendor.CUSTOM_SENSOR_READ")
        assertEquals(PermissionCategory.SENSORS_AND_ACTIVITY, custom.category)
        assertFalse(custom.humanName.isBlank())
    }

    @Test
    fun `review engine separates verified needs review, not checked, and looks okay`() {
        val now = 1_700_000_000_000L
        val app = sampleApp(
            packageName = "com.example.tracker",
            appName = "Sample Maps",
            isSystemApp = false,
            permissions = listOf(
                AppPermissionInfo(
                    name = "android.permission.ACCESS_BACKGROUND_LOCATION",
                    humanName = "Background location",
                    plainExplanation = "Access location in background",
                    category = PermissionCategory.LOCATION,
                    protectionType = PermissionProtectionType.RUNTIME_DANGEROUS,
                    grantState = PermissionGrantState.ALLOWED,
                    scopeLabel = "Always / Background",
                    isSensitive = true,
                    isBackgroundCapable = true
                )
            ),
            specialAccesses = listOf(
                SpecialAccessStatus(
                    type = SpecialAccessType.DISPLAY_OVER_OTHER_APPS,
                    label = "Display over other apps",
                    description = "Draws overlays",
                    checkStatus = CheckStatus.UNKNOWN,
                    isDeclaredOrCapable = true,
                    verifiedByPublicApi = false,
                    sourceNote = "Declared only",
                    settingsDestination = SettingsDestination.OverlaySettings("com.example.tracker")
                )
            ),
            hasBgLocation = true
        )

        val findings = PrivacyReviewEngine.evaluate(
            apps = listOf(app),
            controls = listOf(
                DeviceControlItem(
                    id = "location",
                    title = "Location services",
                    statusLabel = "Off",
                    stateKind = ControlStateKind.OFF,
                    detail = "Off",
                    sourceInfo = DataSourceInfo("LocationManager", MetricFreshness.LIVE, now),
                    settingsDestination = SettingsDestination.LocationSettings,
                    fallbackPath = "Settings -> Location"
                )
            ),
            usageAccessGranted = false,
            observedAtMillis = now
        )

        assertTrue(findings.any { it.ruleId == "APP_BG_LOCATION" && it.category == ReviewCategory.NEEDS_REVIEW })
        assertTrue(findings.any { it.ruleId == "UNVERIFIED_DISPLAY_OVER_OTHER_APPS" && it.category == ReviewCategory.NOT_CHECKED })
        assertTrue(findings.any { it.ruleId == "BOUNDARY_USAGE_ACCESS" && it.category == ReviewCategory.NOT_CHECKED })
        assertTrue(findings.any { it.ruleId == "DEVICE_LOCATION_OFF" && it.category == ReviewCategory.LOOKS_OKAY })
    }

    @Test
    fun `review engine emits looks okay when no trigger exists`() {
        val findings = PrivacyReviewEngine.evaluate(
            apps = emptyList(),
            controls = emptyList(),
            usageAccessGranted = true,
            observedAtMillis = 1_700_000_000_000L
        )
        assertEquals(1, findings.size)
        assertEquals(ReviewCategory.LOOKS_OKAY, findings.first().category)
    }

    @Test
    fun `permission matrix counts states and flags snapshot changes`() {
        val permAllowed = AppPermissionInfo(
            name = "android.permission.CAMERA",
            humanName = "Camera",
            plainExplanation = "Take photos",
            category = PermissionCategory.CAMERA,
            protectionType = PermissionProtectionType.RUNTIME_DANGEROUS,
            grantState = PermissionGrantState.ALLOWED,
            isSensitive = true,
            isBackgroundCapable = false
        )
        val permDenied = permAllowed.copy(grantState = PermissionGrantState.DENIED)

        val app1 = sampleApp("com.a", "Alpha", false, listOf(permAllowed), emptyList(), false)
        val app2 = sampleApp("com.b", "Beta", false, listOf(permDenied), emptyList(), false)

        val matrix = PermissionMatrixBuilder.build(
            apps = listOf(app1, app2),
            previousSnapshotGrantsByPkg = mapOf("com.a" to emptySet(), "com.b" to emptySet())
        )

        assertEquals(1, matrix.size)
        val row = matrix.first()
        assertEquals(2, row.requestedCount)
        assertEquals(1, row.allowedCount)
        assertEquals(1, row.deniedCount)
        assertTrue(row.changedSincePreviousSnapshot)
    }

    @Test
    fun `report formatter redacts sensitive identifiers completely when enabled`() {
        val app = sampleApp(
            packageName = "com.secret.wallet",
            appName = "Secret Wallet",
            isSystemApp = false,
            permissions = emptyList(),
            specialAccesses = emptyList(),
            hasBgLocation = false
        )
        val profile = DeviceProfile(
            manufacturer = "Google",
            model = "Pixel 3a XL",
            deviceCodename = "bonito",
            product = "bonito",
            board = "bonito",
            hardware = "bonito",
            brand = "google",
            androidRelease = "12",
            apiLevel = 32,
            buildId = "SP2A.220505.008",
            securityPatch = "2022-05-05",
            fingerprint = "google/bonito",
            kernelVersion = "4.9",
            uptimeMillis = 123456L,
            is64Bit = true,
            socManufacturer = "Qualcomm",
            socModel = "SDM670",
            supportedAbis = listOf("arm64-v8a"),
            coreCount = 8,
            coreFrequenciesKhz = List(8) { null },
            totalRamBytes = 4_000_000_000L,
            availableRamBytes = 1_500_000_000L,
            lowMemory = false,
            totalStorageBytes = 64_000_000_000L,
            availableStorageBytes = 32_000_000_000L,
            screenWidthPx = 1080,
            screenHeightPx = 2160,
            densityDpi = 400,
            refreshRateHz = 60f,
            batteryLevelPct = 85,
            chargingStatus = "Discharging",
            pluggedType = "On battery",
            batteryHealth = "Good",
            batteryTemperatureC = 29.0f,
            batteryVoltageMv = 4000,
            batteryTechnology = "Li-ion",
            sensors = emptyList(),
            activeTransports = listOf("Wi-Fi"),
            isMetered = false,
            isValidated = true,
            wifiStatus = "Enabled",
            bluetoothStatus = "Disabled",
            nfcStatus = "Enabled",
            cellularNetworkType = "Standby",
            observedAtMillis = 1_700_000_000_000L
        )

        val report = ReportFormatter.buildReport(
            generatedAtMillis = 1_700_000_000_000L,
            visibilityScopeLabel = "Full",
            deviceProfile = profile,
            controls = emptyList(),
            reviewItems = emptyList(),
            apps = listOf(app),
            options = ExportRedactionOptions(
                redactPackageIds = true,
                redactAppNames = true,
                redactDeviceIdentifiers = true
            )
        )
        val json = ReportFormatter.toJson(report)
        val text = ReportFormatter.toHumanText(report)

        assertFalse(json.contains("com.secret.wallet"))
        assertFalse(json.contains("Secret Wallet"))
        assertFalse(json.contains("Pixel 3a XL"))
        assertFalse(json.contains("SP2A.220505.008"))
        assertFalse(text.contains("com.secret.wallet"))
        assertTrue(json.contains("pkg-1"))
        assertTrue(json.contains("App #1"))
    }

    @Test
    fun `review engine emits verified special access rules with full provenance`() {
        val now = 1_700_000_000_000L
        val app = sampleApp(
            packageName = "com.example.helper",
            appName = "Helper Service",
            isSystemApp = false,
            permissions = emptyList(),
            specialAccesses = listOf(
                SpecialAccessStatus(
                    type = SpecialAccessType.ACCESSIBILITY_SERVICE,
                    label = "Accessibility service",
                    description = "Reads screen UI",
                    checkStatus = CheckStatus.ALLOWED,
                    isDeclaredOrCapable = true,
                    verifiedByPublicApi = true,
                    sourceNote = "AccessibilityManager.getEnabledAccessibilityServiceList",
                    settingsDestination = SettingsDestination.AccessibilitySettings
                ),
                SpecialAccessStatus(
                    type = SpecialAccessType.BATTERY_OPTIMIZATION_EXEMPT,
                    label = "Battery optimization exemption",
                    description = "Exempt from Doze",
                    checkStatus = CheckStatus.ALLOWED,
                    isDeclaredOrCapable = true,
                    verifiedByPublicApi = true,
                    sourceNote = "PowerManager.isIgnoringBatteryOptimizations",
                    settingsDestination = SettingsDestination.BatteryOptimizationSettings
                )
            ),
            hasBgLocation = false
        )

        val findings = PrivacyReviewEngine.evaluate(
            apps = listOf(app),
            controls = emptyList(),
            usageAccessGranted = true,
            observedAtMillis = now
        )

        val acc = findings.firstOrNull { it.ruleId == "SPECIAL_ACCESSIBILITY_SERVICE" }
        assertTrue(acc != null && acc.category == ReviewCategory.NEEDS_REVIEW && acc.ruleVersion.isNotBlank())
        assertEquals("com.example.helper", acc?.packageName)
        assertTrue(findings.any { it.ruleId == "SPECIAL_BATTERY_OPTIMIZATION_EXEMPT" && it.category == ReviewCategory.NEEDS_REVIEW })
    }

    @Test
    fun `permission catalog covers core sensitive categories cleanly`() {
        val cases = mapOf(
            "android.permission.CAMERA" to PermissionCategory.CAMERA,
            "android.permission.RECORD_AUDIO" to PermissionCategory.MICROPHONE,
            "android.permission.READ_CONTACTS" to PermissionCategory.CONTACTS,
            "android.permission.READ_CALENDAR" to PermissionCategory.CALENDAR,
            "android.permission.READ_CALL_LOG" to PermissionCategory.PHONE,
            "android.permission.READ_SMS" to PermissionCategory.SMS,
            "android.permission.BLUETOOTH_CONNECT" to PermissionCategory.NEARBY_DEVICES,
            "android.permission.POST_NOTIFICATIONS" to PermissionCategory.NOTIFICATIONS,
            "android.permission.health.READ_HEART_RATE" to PermissionCategory.HEALTH,
            "android.permission.READ_MEDIA_IMAGES" to PermissionCategory.PHOTOS_AND_VIDEOS,
            "android.permission.MANAGE_EXTERNAL_STORAGE" to PermissionCategory.FILES
        )
        cases.forEach { (perm, expected) ->
            val info = PermissionCatalog.describe(perm)
            assertEquals("Mismatch for $perm", expected, info.category)
            assertTrue(info.plainExplanation.isNotBlank())
        }
    }

    @Test
    fun `permission catalog maps QUERY_ALL_PACKAGES and common system permissions cleanly`() {
        val queryAll = PermissionCatalog.describe("android.permission.QUERY_ALL_PACKAGES")
        assertEquals("Query all installed packages", queryAll.humanName)
        assertTrue(queryAll.plainExplanation.contains("Android 11+"))
    }

    @Test
    fun `review engine triggers dev options rule for NEEDS_ACTION state`() {
        val now = 1_700_000_000_000L
        val findings = PrivacyReviewEngine.evaluate(
            apps = emptyList(),
            controls = listOf(
                DeviceControlItem(
                    id = "dev_options",
                    title = "Developer options / USB debugging",
                    statusLabel = "USB debugging On",
                    stateKind = ControlStateKind.NEEDS_ACTION,
                    detail = "Developer Options: On · USB debugging: On.",
                    sourceInfo = DataSourceInfo("Settings.Global", MetricFreshness.LIVE, now),
                    settingsDestination = SettingsDestination.DeveloperSettings,
                    fallbackPath = "Settings -> System -> Developer options"
                )
            ),
            usageAccessGranted = true,
            observedAtMillis = now
        )
        assertTrue(findings.any { it.ruleId == "DEVICE_DEV_ADB" && it.category == ReviewCategory.NEEDS_REVIEW })
    }

    @Test
    fun `activity label disambiguates duplicate app names cleanly`() {
        val dup = setOf("Noesis")
        assertEquals(
            "Noesis (full)",
            formatDisambiguatedAppLabel("Noesis", "com.noesis.privacylens.full", dup)
        )
        assertEquals(
            "Noesis (privacylens)",
            formatDisambiguatedAppLabel("Noesis", "com.noesis.privacylens", dup)
        )
        assertEquals(
            "Chrome",
            formatDisambiguatedAppLabel("Chrome", "com.android.chrome", dup)
        )
    }

    @Test
    fun `doc inline code formatter removes backticks cleanly`() {
        val formatted = formatDocInlineCode("Uses `UsageStatsManager` and `NetworkStatsManager`.", Color.Gray)
        assertFalse(formatted.text.contains('`'))
        assertEquals("Uses UsageStatsManager and NetworkStatsManager.", formatted.text)
    }

    @Test
    fun `crypto manager fails closed instead of returning plaintext when keystore fails`() {
        val brokenCrypto = CryptoManager(object : KeystoreAead {
            override fun encrypt(plainBytes: ByteArray): Pair<ByteArray, ByteArray> {
                error("Simulated Keystore outage")
            }

            override fun decrypt(iv: ByteArray, cipherBytes: ByteArray): ByteArray {
                error("Simulated Keystore outage")
            }
        })

        var threw = false
        try {
            brokenCrypto.encrypt("sensitive-note")
        } catch (err: IllegalStateException) {
            threw = true
            assertFalse(err.message.orEmpty().contains("sensitive-note"))
        }
        assertTrue("CryptoManager.encrypt must fail closed", threw)
    }

    private fun sampleApp(
        packageName: String,
        appName: String,
        isSystemApp: Boolean,
        permissions: List<AppPermissionInfo>,
        specialAccesses: List<SpecialAccessStatus>,
        hasBgLocation: Boolean
    ) = InstalledAppSummary(
        packageName = packageName,
        appName = appName,
        versionName = "1.0",
        versionCode = 1L,
        targetSdk = 35,
        isSystemApp = isSystemApp,
        isEnabled = true,
        installerPackage = "com.android.vending",
        firstInstallTimeMillis = 1_700_000_000_000L,
        lastUpdateTimeMillis = 1_700_000_000_000L,
        uid = 10123,
        permissions = permissions,
        specialAccesses = specialAccesses,
        requestedPermissionCount = permissions.size,
        grantedSensitivePermissionCount = permissions.count { it.isSensitive && it.grantState == PermissionGrantState.ALLOWED },
        verifiedSpecialAccessCount = specialAccesses.count { it.verifiedByPublicApi && it.checkStatus == CheckStatus.ALLOWED },
        hasBackgroundLocationGranted = hasBgLocation
    )
}
