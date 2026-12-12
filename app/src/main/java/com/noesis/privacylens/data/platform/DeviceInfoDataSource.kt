package com.noesis.privacylens.data.platform

import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.SensorPrivacyManager
import android.hardware.display.DisplayManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.telephony.TelephonyManager
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import com.noesis.privacylens.domain.model.ControlStateKind
import com.noesis.privacylens.domain.model.DataSourceInfo
import com.noesis.privacylens.domain.model.DeviceControlItem
import com.noesis.privacylens.domain.model.DeviceProfile
import com.noesis.privacylens.domain.model.MetricFreshness
import com.noesis.privacylens.domain.model.SensorSpec
import com.noesis.privacylens.domain.model.SettingsDestination
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceInfoDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    suspend fun loadDeviceProfile(): DeviceProfile = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        val ramLoaded = runCatching { activityManager?.getMemoryInfo(memoryInfo); true }.getOrDefault(false)

        val storageStats = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.totalBytes to stat.availableBytes
        }.getOrNull()

        val displayMetrics = readDisplayMetrics()
        val battery = readBatterySnapshot()
        val sensors = readSensors()
        val networkSnapshot = readConnectivitySnapshot()
        val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        val socManufacturer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MANUFACTURER.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
        } else null

        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
        } else null

        DeviceProfile(
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            deviceCodename = Build.DEVICE,
            product = Build.PRODUCT,
            board = Build.BOARD,
            hardware = Build.HARDWARE,
            brand = Build.BRAND,
            androidRelease = Build.VERSION.RELEASE ?: "Unknown",
            apiLevel = Build.VERSION.SDK_INT,
            buildId = Build.DISPLAY ?: Build.ID,
            securityPatch = Build.VERSION.SECURITY_PATCH.takeIf { !it.isNullOrBlank() },
            fingerprint = Build.FINGERPRINT,
            kernelVersion = readKernelVersion(),
            uptimeMillis = SystemClock.elapsedRealtime(),
            is64Bit = Process.is64Bit(),
            socManufacturer = socManufacturer,
            socModel = socModel,
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            coreCount = coreCount,
            coreFrequenciesKhz = readCoreFrequencies(coreCount),
            totalRamBytes = if (ramLoaded) memoryInfo.totalMem else null,
            availableRamBytes = if (ramLoaded) memoryInfo.availMem else null,
            lowMemory = if (ramLoaded) memoryInfo.lowMemory else null,
            totalStorageBytes = storageStats?.first,
            availableStorageBytes = storageStats?.second,
            screenWidthPx = displayMetrics.widthPx,
            screenHeightPx = displayMetrics.heightPx,
            densityDpi = displayMetrics.densityDpi,
            refreshRateHz = displayMetrics.refreshRateHz,
            batteryLevelPct = battery.levelPct,
            chargingStatus = battery.statusLabel,
            pluggedType = battery.pluggedLabel,
            batteryHealth = battery.healthLabel,
            batteryTemperatureC = battery.temperatureC,
            batteryVoltageMv = battery.voltageMv,
            batteryTechnology = battery.technology,
            sensors = sensors,
            activeTransports = networkSnapshot.transports,
            isMetered = networkSnapshot.isMetered,
            isValidated = networkSnapshot.isValidated,
            wifiStatus = readWifiStatus(),
            bluetoothStatus = readBluetoothStatus(),
            nfcStatus = readNfcStatus(),
            cellularNetworkType = readCellularSummary(networkSnapshot.hasCellularTransport),
            observedAtMillis = now
        )
    }

    suspend fun loadDeviceControls(): List<DeviceControlItem> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val items = mutableListOf<DeviceControlItem>()

        // Camera & Microphone privacy toggles (API 31+ supportsSensorToggle only; state itself is private to OS)
        items += buildSensorPrivacyItem("camera_toggle", "Camera privacy toggle", isCamera = true, now = now)
        items += buildSensorPrivacyItem("mic_toggle", "Microphone privacy toggle", isCamera = false, now = now)

        // Location services
        val locationOn = isLocationEnabled()
        items += DeviceControlItem(
            id = "location",
            title = "Location services",
            statusLabel = when (locationOn) {
                true -> "On"
                false -> "Off"
                null -> "Unknown"
            },
            stateKind = when (locationOn) {
                true -> ControlStateKind.ON
                false -> ControlStateKind.OFF
                null -> ControlStateKind.UNAVAILABLE
            },
            detail = if (locationOn == true) {
                "Apps with location permission can request device location."
            } else {
                "Device-wide location services are turned off."
            },
            sourceInfo = DataSourceInfo("LocationManager.isLocationEnabled", MetricFreshness.LIVE, now),
            settingsDestination = SettingsDestination.LocationSettings,
            fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.LocationSettings)
        )

        // Wi-Fi
        val wifiStatus = readWifiBoolean()
        items += DeviceControlItem(
            id = "wifi",
            title = "Wi-Fi",
            statusLabel = when (wifiStatus) {
                true -> "On"
                false -> "Off"
                null -> "Unknown"
            },
            stateKind = when (wifiStatus) {
                true -> ControlStateKind.ON
                false -> ControlStateKind.OFF
                null -> ControlStateKind.UNAVAILABLE
            },
            detail = "Wireless LAN radio state reported by WifiManager.",
            sourceInfo = DataSourceInfo("WifiManager.isWifiEnabled", MetricFreshness.LIVE, now),
            settingsDestination = SettingsDestination.WifiSettings,
            fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.WifiSettings)
        )

        // Bluetooth
        val btEnabled = readBluetoothBoolean()
        items += DeviceControlItem(
            id = "bluetooth",
            title = "Bluetooth",
            statusLabel = when (btEnabled) {
                true -> "On"
                false -> "Off"
                null -> "Unknown"
            },
            stateKind = when (btEnabled) {
                true -> ControlStateKind.ON
                false -> ControlStateKind.OFF
                null -> ControlStateKind.UNAVAILABLE
            },
            detail = "Bluetooth adapter power state; scanning requires separate app permissions on Android 12+.",
            sourceInfo = DataSourceInfo("BluetoothManager.adapter.isEnabled", MetricFreshness.LIVE, now),
            settingsDestination = SettingsDestination.BluetoothSettings,
            fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.BluetoothSettings)
        )

        // NFC
        val nfcAdapter = runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()
        val nfcKind = when {
            nfcAdapter == null -> ControlStateKind.UNAVAILABLE
            nfcAdapter.isEnabled -> ControlStateKind.ON
            else -> ControlStateKind.OFF
        }
        items += DeviceControlItem(
            id = "nfc",
            title = "NFC",
            statusLabel = when {
                nfcAdapter == null -> "Not supported"
                nfcAdapter.isEnabled -> "On"
                else -> "Off"
            },
            stateKind = nfcKind,
            detail = if (nfcAdapter == null) "No NFC hardware adapter reported on this device." else "Near-field communication radio state.",
            sourceInfo = DataSourceInfo("NfcAdapter.getDefaultAdapter", MetricFreshness.LIVE, now),
            settingsDestination = SettingsDestination.NfcSettings,
            fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.NfcSettings)
        )

        // Airplane mode
        val airplane = readGlobalSettingBool(Settings.Global.AIRPLANE_MODE_ON)
        items += DeviceControlItem(
            id = "airplane",
            title = "Airplane mode",
            statusLabel = when (airplane) {
                true -> "On"
                false -> "Off"
                null -> "Unknown"
            },
            stateKind = when (airplane) {
                true -> ControlStateKind.ON
                false -> ControlStateKind.OFF
                null -> ControlStateKind.UNAVAILABLE
            },
            detail = "Disables cellular, Wi-Fi, and Bluetooth radios unless re-enabled individually.",
            sourceInfo = DataSourceInfo("Settings.Global.AIRPLANE_MODE_ON", MetricFreshness.LIVE, now),
            settingsDestination = SettingsDestination.AirplaneModeSettings,
            fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.AirplaneModeSettings)
        )

        // Battery Saver
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batterySaver = runCatching { powerManager?.isPowerSaveMode }.getOrNull()
        items += DeviceControlItem(
            id = "battery_saver",
            title = "Battery Saver",
            statusLabel = when (batterySaver) {
                true -> "On"
                false -> "Off"
                null -> "Unknown"
            },
            stateKind = when (batterySaver) {
                true -> ControlStateKind.ON
                false -> ControlStateKind.OFF
                null -> ControlStateKind.UNAVAILABLE
            },
            detail = "Restricts background activity and visual effects to conserve battery.",
            sourceInfo = DataSourceInfo("PowerManager.isPowerSaveMode", MetricFreshness.LIVE, now),
            settingsDestination = SettingsDestination.BatterySaverSettings,
            fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.BatterySaverSettings)
        )

        // Data Saver
        val connManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val restrictStatus = runCatching { connManager?.restrictBackgroundStatus }.getOrNull()
        val dataSaverLabel = when (restrictStatus) {
            ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED -> "On (Restricted)"
            ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED -> "On (App exempted)"
            ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED -> "Off"
            else -> "Unknown"
        }
        items += DeviceControlItem(
            id = "data_saver",
            title = "Data Saver",
            statusLabel = dataSaverLabel,
            stateKind = when (restrictStatus) {
                ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED,
                ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED -> ControlStateKind.ON
                ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED -> ControlStateKind.OFF
                else -> ControlStateKind.UNAVAILABLE
            },
            detail = "Limits background data usage on metered networks.",
            sourceInfo = DataSourceInfo("ConnectivityManager.restrictBackgroundStatus", MetricFreshness.LIVE, now),
            settingsDestination = SettingsDestination.DataSaverSettings,
            fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.DataSaverSettings)
        )

        // VPN transport
        val netSnap = readConnectivitySnapshot()
        items += DeviceControlItem(
            id = "vpn_transport",
            title = "Active VPN transport",
            statusLabel = when (netSnap.hasVpnTransport) {
                true -> "Active"
                false -> "None detected"
                null -> "Unknown"
            },
            stateKind = when (netSnap.hasVpnTransport) {
                true -> ControlStateKind.ON
                false -> ControlStateKind.OFF
                null -> ControlStateKind.UNAVAILABLE
            },
            detail = "Checks whether the active default network advertises TRANSPORT_VPN. Does not inspect which VPN app or tunnel protocol is active.",
            sourceInfo = DataSourceInfo("ConnectivityManager.NetworkCapabilities", MetricFreshness.LIVE, now),
            settingsDestination = SettingsDestination.VpnSettings,
            fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.VpnSettings)
        )

        // Battery & charging
        val battery = readBatterySnapshot()
        items += DeviceControlItem(
            id = "battery",
            title = "Battery & charging",
            statusLabel = battery.levelPct?.let { "$it% · ${battery.statusLabel}" } ?: "Unknown",
            stateKind = ControlStateKind.INFO,
            detail = "Plugged: ${battery.pluggedLabel}. Health: ${battery.healthLabel}.",
            sourceInfo = DataSourceInfo("Intent.ACTION_BATTERY_CHANGED", MetricFreshness.LIVE, now),
            settingsDestination = SettingsDestination.BatterySaverSettings,
            fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.BatterySaverSettings)
        )

        // Hotspot / tethering (honest limitation)
        items += DeviceControlItem(
            id = "hotspot",
            title = "Hotspot / tethering",
            statusLabel = "Not exposed by Android",
            stateKind = ControlStateKind.UNAVAILABLE,
            detail = "Android does not expose Wi-Fi hotspot state through a public third-party API. Tap to inspect in Settings.",
            sourceInfo = DataSourceInfo("No public third-party API", MetricFreshness.UNAVAILABLE, now),
            settingsDestination = SettingsDestination.WirelessSettings,
            fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.WirelessSettings)
        )

        // Developer options & USB debugging
        val devEnabled = readGlobalSettingBool(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)
        val adbEnabled = readGlobalSettingBool(Settings.Global.ADB_ENABLED)
        val devSummary = when {
            adbEnabled == true -> "USB debugging On"
            devEnabled == true -> "Developer options On (ADB Off)"
            devEnabled == false -> "Off"
            else -> "Unknown"
        }
        items += DeviceControlItem(
            id = "dev_options",
            title = "Developer options / USB debugging",
            statusLabel = devSummary,
            stateKind = when {
                adbEnabled == true || devEnabled == true -> ControlStateKind.NEEDS_ACTION
                devEnabled == false -> ControlStateKind.OFF
                else -> ControlStateKind.UNAVAILABLE
            },
            detail = "Developer Options: ${boolWord(devEnabled)} · USB debugging: ${boolWord(adbEnabled)}.",
            sourceInfo = DataSourceInfo("Settings.Global (DEVELOPMENT_SETTINGS_ENABLED, ADB_ENABLED)", MetricFreshness.LIVE, now),
            settingsDestination = SettingsDestination.DeveloperSettings,
            fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.DeveloperSettings)
        )

        items
    }

    private fun buildSensorPrivacyItem(
        id: String,
        title: String,
        isCamera: Boolean,
        now: Long
    ): DeviceControlItem {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return DeviceControlItem(
                id = id,
                title = title,
                statusLabel = "Requires Android 12+",
                stateKind = ControlStateKind.UNAVAILABLE,
                detail = "System-wide sensor privacy toggles were introduced in Android 12 (API 31).",
                sourceInfo = DataSourceInfo("API < 31", MetricFreshness.UNAVAILABLE, now),
                settingsDestination = SettingsDestination.PrivacySettings,
                fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.PrivacySettings)
            )
        }
        val manager = context.getSystemService(SensorPrivacyManager::class.java)
        val sensorId = if (isCamera) SensorPrivacyManager.Sensors.CAMERA else SensorPrivacyManager.Sensors.MICROPHONE
        val supported = runCatching { manager?.supportsSensorToggle(sensorId) }.getOrNull()
        val status = when (supported) {
            true -> "Supported (state private)"
            false -> "Not supported"
            null -> "Unknown"
        }
        return DeviceControlItem(
            id = id,
            title = title,
            statusLabel = status,
            stateKind = if (supported == true) ControlStateKind.INFO else ControlStateKind.UNAVAILABLE,
            detail = if (supported == true) {
                "Hardware/software toggle is supported by this device, but Android does not expose whether it is currently muted to third-party apps. Open Quick Settings or Privacy Settings to toggle."
            } else {
                "Device does not report support for this system sensor toggle."
            },
            sourceInfo = DataSourceInfo("SensorPrivacyManager.supportsSensorToggle", MetricFreshness.STATIC, now),
            settingsDestination = SettingsDestination.PrivacySettings,
            fallbackPath = SettingsNavigator.fallbackDescription(SettingsDestination.PrivacySettings)
        )
    }

    private fun readKernelVersion(): String? {
        val proc = runCatching {
            File("/proc/version").takeIf { it.canRead() }?.readText()?.trim()
        }.getOrNull()
        if (!proc.isNullOrBlank()) return proc
        return System.getProperty("os.version")?.takeIf { it.isNotBlank() }
    }

    private fun readCoreFrequencies(coreCount: Int): List<Long?> = (0 until coreCount).map { idx ->
        runCatching {
            val file = File("/sys/devices/system/cpu/cpu$idx/cpufreq/scaling_cur_freq")
            if (file.canRead()) file.readText().trim().toLongOrNull() else null
        }.getOrNull()
    }

    private data class DisplayInfoSnapshot(
        val widthPx: Int,
        val heightPx: Int,
        val densityDpi: Int,
        val refreshRateHz: Float
    )

    private fun readDisplayMetrics(): DisplayInfoSnapshot {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val dm = context.resources.displayMetrics
        val (w, h) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val realMetrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm?.defaultDisplay?.getRealMetrics(realMetrics)
            if (realMetrics.widthPixels > 0) {
                realMetrics.widthPixels to realMetrics.heightPixels
            } else {
                dm.widthPixels to dm.heightPixels
            }
        }
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val refresh = runCatching {
            displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 60f
        }.getOrDefault(60f)

        return DisplayInfoSnapshot(
            widthPx = w,
            heightPx = h,
            densityDpi = dm.densityDpi,
            refreshRateHz = refresh
        )
    }

    private data class BatterySnapshot(
        val levelPct: Int?,
        val statusLabel: String,
        val pluggedLabel: String,
        val healthLabel: String,
        val temperatureC: Float?,
        val voltageMv: Int?,
        val technology: String?
    )

    private fun readBatterySnapshot(): BatterySnapshot {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return BatterySnapshot(null, "Unknown", "Unknown", "Unknown", null, null, null)

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else null

        val statusLabel = when (intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }

        val pluggedLabel = when (intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC adapter"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "On battery"
        }

        val healthLabel = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }

        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempC = if (tempTenths != Int.MIN_VALUE && tempTenths > -500) tempTenths / 10f else null
        val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1).takeIf { it > 0 }
        val tech = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.takeIf { it.isNotBlank() }

        return BatterySnapshot(pct, statusLabel, pluggedLabel, healthLabel, tempC, voltage, tech)
    }

    private fun readSensors(): List<SensorSpec> {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return emptyList()
        return runCatching {
            sm.getSensorList(Sensor.TYPE_ALL).map { s ->
                SensorSpec(
                    name = s.name ?: "Unnamed sensor",
                    vendor = s.vendor ?: "Unknown",
                    typeName = s.stringType?.substringAfterLast('.') ?: "type_${s.type}",
                    version = s.version,
                    resolution = s.resolution,
                    maxRange = s.maximumRange,
                    powerMa = s.power,
                    isWakeUp = s.isWakeUpSensor
                )
            }.sortedBy { it.name.lowercase() }
        }.getOrDefault(emptyList())
    }

    private data class ConnectivitySnapshot(
        val transports: List<String>,
        val isMetered: Boolean?,
        val isValidated: Boolean?,
        val hasVpnTransport: Boolean?,
        val hasCellularTransport: Boolean
    )

    private fun readConnectivitySnapshot(): ConnectivitySnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return ConnectivitySnapshot(emptyList(), null, null, null, false)
        return runCatching {
            val active = cm.activeNetwork
            val caps = active?.let { cm.getNetworkCapabilities(it) }
            if (caps == null) {
                ConnectivitySnapshot(emptyList(), null, null, false, false)
            } else {
                val transports = buildList {
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add("Wi-Fi")
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add("Cellular")
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add("VPN")
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) add("Ethernet")
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) add("Bluetooth")
                }
                ConnectivitySnapshot(
                    transports = transports,
                    isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
                    isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                    hasVpnTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN),
                    hasCellularTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                )
            }
        }.getOrElse {
            ConnectivitySnapshot(emptyList(), null, null, null, false)
        }
    }

    private fun isLocationEnabled(): Boolean? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lm.isLocationEnabled
            } else {
                @Suppress("DEPRECATION")
                Settings.Secure.getInt(context.contentResolver, Settings.Secure.LOCATION_MODE, 0) != 0
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun readWifiBoolean(): Boolean? {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
        return runCatching { wm.isWifiEnabled }.getOrNull()
    }

    private fun readWifiStatus(): String = when (readWifiBoolean()) {
        true -> "Enabled"
        false -> "Disabled"
        null -> "Unavailable"
    }

    private fun readBluetoothBoolean(): Boolean? {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return null
        return runCatching { bm.adapter?.isEnabled }.getOrNull()
    }

    private fun readBluetoothStatus(): String {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = bm?.adapter ?: return "Not supported"
        return runCatching {
            if (adapter.isEnabled) "Enabled" else "Disabled"
        }.getOrElse { "Restricted by OS" }
    }

    private fun readNfcStatus(): String {
        val adapter = runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull() ?: return "Not supported"
        return if (adapter.isEnabled) "Enabled" else "Disabled"
    }

    private fun readCellularSummary(hasCellularTransport: Boolean): String {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return if (hasCellularTransport) "Cellular active" else "No cellular hardware"
        return runCatching {
            if (tm.phoneType == TelephonyManager.PHONE_TYPE_NONE) {
                "No cellular radio"
            } else {
                val op = tm.networkOperatorName?.takeIf { it.isNotBlank() }
                if (op != null) "Active ($op)" else if (hasCellularTransport) "Cellular active" else "Standby / SIM status private"
            }
        }.getOrElse {
            if (hasCellularTransport) "Cellular active" else "Not exposed without Phone permission"
        }
    }

    private fun readGlobalSettingBool(key: String): Boolean? = runCatching {
        when (Settings.Global.getInt(context.contentResolver, key, -1)) {
            1 -> true
            0 -> false
            else -> null
        }
    }.getOrNull()

    private fun boolWord(value: Boolean?): String = when (value) {
        true -> "On"
        false -> "Off"
        null -> "Unknown"
    }
}
