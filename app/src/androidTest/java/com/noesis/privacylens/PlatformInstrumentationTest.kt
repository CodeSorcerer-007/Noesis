package com.noesis.privacylens

import android.Manifest
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.noesis.privacylens.data.local.CryptoManager
import com.noesis.privacylens.data.platform.AppInventoryDataSource
import com.noesis.privacylens.data.platform.DeviceInfoDataSource
import com.noesis.privacylens.data.platform.SettingsNavigator
import com.noesis.privacylens.domain.model.CheckStatus
import com.noesis.privacylens.domain.model.SettingsDestination
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlatformInstrumentationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun selfManifestHasNoInternetPermission() {
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(
            "App must NOT request INTERNET permission",
            Manifest.permission.INTERNET in perms
        )
    }

    @Test
    fun deviceInfoDataSourceReadsRealPlatformFieldsWithoutCrashing() = runBlocking {
        val ds = DeviceInfoDataSource(context)
        val profile = ds.loadDeviceProfile()
        val controls = ds.loadDeviceControls()

        assertTrue(profile.model.isNotBlank())
        assertTrue(profile.apiLevel >= 26)
        assertTrue(profile.coreCount >= 1)
        assertEquals(profile.coreCount, profile.coreFrequenciesKhz.size)
        assertTrue(controls.isNotEmpty())
        assertTrue(controls.any { it.id == "hotspot" && it.statusLabel == "Not exposed by Android" })
    }

    @Test
    fun appInventoryDataSourceInspectsSelfAndDoesNotOverclaimOtherApps() = runBlocking {
        val ds = AppInventoryDataSource(context)
        val apps = ds.loadVisibleApps()

        assertTrue(apps.isNotEmpty())
        val self = apps.firstOrNull { it.packageName == context.packageName }
        assertTrue("Self package must be visible", self != null)

        // Verify other packages declaring overlay or unknown-apps are never marked verified Allowed
        apps.filter { it.packageName != context.packageName }.forEach { other ->
            other.specialAccesses.forEach { sp ->
                if (!sp.verifiedByPublicApi) {
                    assertNotEquals(CheckStatus.ALLOWED, sp.checkStatus)
                }
            }
        }
    }

    @Test
    fun keystoreCryptoRoundTripsSensitiveStrings() {
        val crypto = CryptoManager()
        val secret = "Audit note: reviewed com.example.app camera grant"
        val encrypted = crypto.encrypt(secret)
        assertNotEquals(secret, encrypted)
        assertEquals(secret, crypto.decrypt(encrypted))
    }

    @Test
    fun settingsFallbackDescriptionsExistForAllCoreTargets() {
        assertTrue(SettingsNavigator.fallbackDescription(SettingsDestination.UsageAccessSettings).isNotBlank())
        assertTrue(SettingsNavigator.fallbackDescription(SettingsDestination.PrivacyDashboard).isNotBlank())
        assertTrue(SettingsNavigator.fallbackDescription(SettingsDestination.PermissionManager).isNotBlank())
    }
}
