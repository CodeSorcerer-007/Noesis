package com.noesis.privacylens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.noesis.privacylens.ui.navigation.NoesisNavigationRail
import com.noesis.privacylens.ui.navigation.TopDestination
import com.noesis.privacylens.ui.screens.AppFilter
import com.noesis.privacylens.domain.logic.PermissionMatrixBuilder
import com.noesis.privacylens.domain.logic.PrivacyReviewEngine
import com.noesis.privacylens.domain.model.AppPermissionInfo
import com.noesis.privacylens.domain.model.ControlStateKind
import com.noesis.privacylens.domain.model.DataSourceInfo
import com.noesis.privacylens.domain.model.DeviceControlItem
import com.noesis.privacylens.domain.model.DeviceProfile
import com.noesis.privacylens.domain.model.InstalledAppSummary
import com.noesis.privacylens.domain.model.MetricFreshness
import com.noesis.privacylens.domain.model.PermissionCategory
import com.noesis.privacylens.domain.model.PermissionGrantState
import com.noesis.privacylens.domain.model.PermissionProtectionType
import com.noesis.privacylens.domain.model.SettingsDestination
import com.noesis.privacylens.domain.model.UserPreferences
import com.noesis.privacylens.ui.PrivacyLensUiState
import com.noesis.privacylens.ui.screens.ActivityScreen
import com.noesis.privacylens.ui.screens.AppDetailScreen
import com.noesis.privacylens.ui.screens.AppsScreen
import com.noesis.privacylens.ui.screens.DeviceScreen
import com.noesis.privacylens.ui.screens.OverviewScreen
import com.noesis.privacylens.ui.screens.PermissionsExplorerScreen
import com.noesis.privacylens.ui.screens.SettingsScreen
import com.noesis.privacylens.ui.theme.NoesisTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NoesisComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun overviewScreenDisplaysDeviceSummaryControlsAndReviewChecklist() {
        val state = fixtureUiState()
        composeRule.setContent {
            NoesisTheme {
                OverviewScreen(
                    state = state,
                    onRefresh = {},
                    onDismissOnboarding = {},
                    onOpenSettings = {},
                    onOpenAppDetail = {},
                    onOpenAppsTab = {}
                )
            }
        }

        composeRule.onNodeWithText("Google Pixel 3a XL").assertIsDisplayed()
        composeRule.onNodeWithText("Device-wide privacy controls").assertIsDisplayed()
        composeRule.onNodeWithText("Location services").assertIsDisplayed()
        composeRule.onNodeWithText("Privacy review checklist").assertIsDisplayed()
    }

    @Test
    fun appsScreenSearchFiltersInstantlyAndOpensAppDetail() {
        var clickedPkg: String? = null
        val state = fixtureUiState()
        composeRule.setContent {
            NoesisTheme {
                AppsScreen(
                    state = state,
                    onOpenAppDetail = { clickedPkg = it }
                )
            }
        }

        composeRule.onNodeWithText("Search app name or package ID").performTextInput("Signal")
        composeRule.onNodeWithText("Signal Demo").assertIsDisplayed()
        composeRule.onNodeWithText("Signal Demo").performClick()
        assertEquals("org.thoughtcrime.securesms", clickedPkg)
    }

    @Test
    fun permissionsExplorerRendersMatrixCountsAndExpansion() {
        val state = fixtureUiState()
        composeRule.setContent {
            NoesisTheme {
                PermissionsExplorerScreen(
                    state = state,
                    onOpenAppDetail = {},
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNodeWithText("Can take photos and record video").assertIsDisplayed()
        composeRule.onNodeWithText("1 allowed").assertIsDisplayed()
        composeRule.onNodeWithText("Can take photos and record video").performClick()
        composeRule.onNodeWithText("Signal Demo").assertIsDisplayed()
    }

    @Test
    fun activityScreenExplainsUsageAccessHonestlyWhenDenied() {
        val state = fixtureUiState(usageAccessGranted = false)
        composeRule.setContent {
            NoesisTheme {
                ActivityScreen(
                    state = state,
                    onSelectWindow = {},
                    onOpenSettings = {},
                    onOpenAppDetail = {},
                    onCaptureSnapshotNow = {}
                )
            }
        }

        composeRule.onNodeWithText("Optional Usage Access required").assertIsDisplayed()
        composeRule.onNodeWithText("Open Usage Access Settings").assertIsDisplayed()
    }

    @Test
    fun deviceScreenShowsNotExposedInsteadOfFakeZeroFrequencies() {
        val state = fixtureUiState()
        composeRule.setContent {
            NoesisTheme {
                DeviceScreen(
                    state = state,
                    onOpenSettings = {}
                )
            }
        }

        composeRule.onNodeWithText("Core 0 frequency").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Not exposed by Android").onFirst().assertIsDisplayed()
    }

    @Test
    fun appDetailAndSettingsExportPreviewRenderAllCoreControls() {
        val state = fixtureUiState()
        val app = state.visibleApps.first()
        composeRule.setContent {
            NoesisTheme {
                AppDetailScreen(
                    app = app,
                    usageAccessGranted = false,
                    noteFlow = flowOf(null),
                    onBack = {},
                    onOpenSettings = {},
                    onSaveNote = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithText("Identity").assertIsDisplayed()
        composeRule.onNodeWithText("Permissions").assertIsDisplayed()
        composeRule.onNodeWithText("Special Access").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Review").performScrollTo().performClick()
        composeRule.onNodeWithTag("review_list").performScrollToNode(hasText("Local audit note (Keystore-encrypted)"))
        composeRule.onNodeWithText("Local audit note (Keystore-encrypted)").assertIsDisplayed()
    }

    @Test
    fun settingsScreenOpensRedactedExportPreviewDialog() {
        val state = fixtureUiState()
        composeRule.setContent {
            NoesisTheme {
                SettingsScreen(
                    state = state,
                    onRefresh = {},
                    onSetTheme = {},
                    onSetSnapshotsEnabled = {},
                    onCaptureSnapshotNow = {},
                    onSetRetention = {},
                    onOpenSettings = {},
                    onBuildExportPreview = {
                        com.noesis.privacylens.domain.logic.ReportFormatter.buildReport(
                            generatedAtMillis = state.lastRefreshedMillis ?: 0L,
                            visibilityScopeLabel = state.visibilityScopeLabel,
                            deviceProfile = state.deviceProfile,
                            controls = state.deviceControls,
                            reviewItems = state.reviewItems,
                            apps = state.visibleApps,
                            options = it
                        )
                    },
                    onSaveExportUri = { _, _, _ -> },
                    onShareExport = { _, _ -> },
                    onDeleteAllData = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasText("Export my report"))
        composeRule.onNodeWithText("Export my report").performClick()
        composeRule.onNodeWithText("Preview & Export Report").assertIsDisplayed()
        composeRule.onNodeWithText("Redact package IDs").assertIsDisplayed()
        composeRule.onNodeWithText("Redact device model & build ID").assertIsDisplayed()
    }

    @Test
    fun overviewAllStatCardsAreInteractiveAndTriggerFilters() {
        var openedAll = false
        val filtersOpened = mutableListOf<AppFilter>()
        val state = fixtureUiState()
        composeRule.setContent {
            NoesisTheme {
                OverviewScreen(
                    state = state,
                    onRefresh = {},
                    onDismissOnboarding = {},
                    onOpenSettings = {},
                    onOpenAppDetail = {},
                    onOpenAppsTab = { openedAll = true },
                    onOpenAppsFilter = { filtersOpened += it }
                )
            }
        }

        composeRule.onNodeWithText("Visible apps").performClick()
        composeRule.onNodeWithText("Sensitive grants").performClick()
        composeRule.onNodeWithText("Verified special").performClick()
        assertEquals(true, openedAll)
        assertEquals(listOf(AppFilter.SENSITIVE, AppFilter.SPECIAL_ACCESS), filtersOpened)
    }

    @Test
    fun landscapeNavigationRailScrollsToDeviceAndSettingsOnShortViewport() {
        var selected: TopDestination = TopDestination.OVERVIEW
        composeRule.setContent {
            NoesisTheme {
                Box(modifier = Modifier.width(96.dp).height(220.dp)) {
                    NoesisNavigationRail(
                        currentTop = selected,
                        onSelectDestination = { selected = it }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Settings").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(TopDestination.SETTINGS, selected)
        composeRule.onNodeWithText("Device").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(TopDestination.DEVICE, selected)
    }

    @Test
    fun appDetailAvoidsDoubleTopInsetWhenOuterPaddingConsumesWindowInsets() {
        val state = fixtureUiState()
        val app = state.visibleApps.first()
        composeRule.setContent {
            NoesisTheme {
                Box(
                    modifier = Modifier
                        .padding(top = 48.dp)
                        .consumeWindowInsets(PaddingValues(top = 48.dp))
                ) {
                    AppDetailScreen(
                        app = app,
                        usageAccessGranted = false,
                        noteFlow = flowOf(null),
                        onBack = {},
                        onOpenSettings = {},
                        onSaveNote = { _, _ -> }
                    )
                }
            }
        }

        val barTop = composeRule.onNodeWithTag("app_detail_top_bar").getUnclippedBoundsInRoot().top
        // TopAppBar starts immediately at the consumed 48dp container edge rather than adding another status bar offset.
        assertEquals(48f, barTop.value, 2f)
    }

    @Test
    fun appDetailActivityShowsZeroBytesDistinctFromUnavailable() {
        val app = fixtureUiState().visibleApps.first().copy(
            lastTimeUsedMillis = 1_700_000_000_000L,
            totalForegroundTimeMillis = 120_000L,
            wifiRxBytes = 0L,
            wifiTxBytes = 0L,
            mobileRxBytes = null,
            mobileTxBytes = null
        )
        composeRule.setContent {
            NoesisTheme {
                AppDetailScreen(
                    app = app,
                    usageAccessGranted = true,
                    noteFlow = flowOf(null),
                    onBack = {},
                    onOpenSettings = {},
                    onSaveNote = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithText("Activity").performScrollTo().performClick()
        composeRule.onAllNodesWithText("0 B").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("Unavailable").onFirst().assertIsDisplayed()
    }

    @Test
    fun exportPreviewCheckboxesExposeMergedAccessibleCheckboxRoleAndDocStripsBackticks() {
        val state = fixtureUiState()
        composeRule.setContent {
            NoesisTheme {
                SettingsScreen(
                    state = state,
                    onRefresh = {},
                    onSetTheme = {},
                    onSetSnapshotsEnabled = {},
                    onCaptureSnapshotNow = {},
                    onSetRetention = {},
                    onOpenSettings = {},
                    onBuildExportPreview = {
                        com.noesis.privacylens.domain.logic.ReportFormatter.buildReport(
                            generatedAtMillis = state.lastRefreshedMillis ?: 0L,
                            visibilityScopeLabel = state.visibilityScopeLabel,
                            deviceProfile = state.deviceProfile,
                            controls = state.deviceControls,
                            reviewItems = state.reviewItems,
                            apps = state.visibleApps,
                            options = it
                        )
                    },
                    onSaveExportUri = { _, _, _ -> },
                    onShareExport = { _, _ -> },
                    onDeleteAllData = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasText("Export my report"))
        composeRule.onNodeWithText("Export my report").performClick()
        val checkboxNode = composeRule.onNodeWithText("Redact package IDs")
        checkboxNode.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
        checkboxNode.assertIsOff()
        checkboxNode.performClick()
        checkboxNode.assertIsOn()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasText("Android Capability Matrix"))
        composeRule.onNodeWithText("Android Capability Matrix").performClick()
        composeRule.onNodeWithText("UsageStatsManager", substring = true).assertIsDisplayed()
        composeRule.onAllNodes(hasText("`", substring = true)).let { nodes ->
            assertEquals(0, nodes.fetchSemanticsNodes().size)
        }
    }

    private fun fixtureUiState(usageAccessGranted: Boolean = false): PrivacyLensUiState {
        val now = 1_700_000_000_000L
        val app = InstalledAppSummary(
            packageName = "org.thoughtcrime.securesms",
            appName = "Signal Demo",
            versionName = "7.0",
            versionCode = 700L,
            targetSdk = 35,
            isSystemApp = false,
            isEnabled = true,
            installerPackage = null,
            firstInstallTimeMillis = now,
            lastUpdateTimeMillis = now,
            uid = 10101,
            permissions = listOf(
                AppPermissionInfo(
                    name = "android.permission.CAMERA",
                    humanName = "Camera",
                    plainExplanation = "Can take photos and record video",
                    category = PermissionCategory.CAMERA,
                    protectionType = PermissionProtectionType.RUNTIME_DANGEROUS,
                    grantState = PermissionGrantState.ALLOWED,
                    isSensitive = true,
                    isBackgroundCapable = false
                )
            ),
            specialAccesses = emptyList(),
            requestedPermissionCount = 1,
            grantedSensitivePermissionCount = 1,
            verifiedSpecialAccessCount = 0,
            hasBackgroundLocationGranted = false
        )
        val controls = listOf(
            DeviceControlItem(
                id = "location",
                title = "Location services",
                statusLabel = "On",
                stateKind = ControlStateKind.ON,
                detail = "Enabled",
                sourceInfo = DataSourceInfo("LocationManager", MetricFreshness.LIVE, now),
                settingsDestination = SettingsDestination.LocationSettings,
                fallbackPath = "Settings -> Location"
            )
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
            uptimeMillis = 50000L,
            is64Bit = true,
            socManufacturer = "Qualcomm",
            socModel = "SDM670",
            supportedAbis = listOf("arm64-v8a"),
            coreCount = 8,
            coreFrequenciesKhz = List(8) { null },
            totalRamBytes = 4_000_000_000L,
            availableRamBytes = 2_000_000_000L,
            lowMemory = false,
            totalStorageBytes = 64_000_000_000L,
            availableStorageBytes = 32_000_000_000L,
            screenWidthPx = 1080,
            screenHeightPx = 2160,
            densityDpi = 400,
            refreshRateHz = 60f,
            batteryLevelPct = 90,
            chargingStatus = "Charging",
            pluggedType = "USB",
            batteryHealth = "Good",
            batteryTemperatureC = 28.5f,
            batteryVoltageMv = 4100,
            batteryTechnology = "Li-ion",
            sensors = emptyList(),
            activeTransports = listOf("Wi-Fi"),
            isMetered = false,
            isValidated = true,
            wifiStatus = "Enabled",
            bluetoothStatus = "Disabled",
            nfcStatus = "Enabled",
            cellularNetworkType = "Standby",
            observedAtMillis = now
        )
        return PrivacyLensUiState(
            isInitialLoading = false,
            isRefreshing = false,
            lastRefreshedMillis = now,
            visibilityScopeLabel = "Apps visible to Privacy Lens (Full device inventory)",
            hasBroadVisibility = true,
            usageAccessGranted = usageAccessGranted,
            deviceProfile = profile,
            deviceControls = controls,
            visibleApps = listOf(app),
            permissionMatrix = PermissionMatrixBuilder.build(listOf(app)),
            reviewItems = PrivacyReviewEngine.evaluate(listOf(app), controls, usageAccessGranted, now),
            preferences = UserPreferences(hasSeenOnboarding = false)
        )
    }
}
