package com.noesis.privacylens.domain.model

enum class ControlStateKind {
    ON,
    OFF,
    UNAVAILABLE,
    NEEDS_ACTION,
    INFO
}

data class DeviceControlItem(
    val id: String,
    val title: String,
    val statusLabel: String,
    val stateKind: ControlStateKind,
    val detail: String,
    val sourceInfo: DataSourceInfo,
    val settingsDestination: SettingsDestination,
    val fallbackPath: String
)

data class SensorSpec(
    val name: String,
    val vendor: String,
    val typeName: String,
    val version: Int,
    val resolution: Float,
    val maxRange: Float,
    val powerMa: Float,
    val isWakeUp: Boolean
)

data class DeviceProfile(
    val manufacturer: String,
    val model: String,
    val deviceCodename: String,
    val product: String,
    val board: String,
    val hardware: String,
    val brand: String,
    val androidRelease: String,
    val apiLevel: Int,
    val buildId: String,
    val securityPatch: String?,
    val fingerprint: String,
    val kernelVersion: String?,
    val uptimeMillis: Long,
    val is64Bit: Boolean,
    val socManufacturer: String?,
    val socModel: String?,
    val supportedAbis: List<String>,
    val coreCount: Int,
    val coreFrequenciesKhz: List<Long?>,
    val totalRamBytes: Long?,
    val availableRamBytes: Long?,
    val lowMemory: Boolean?,
    val totalStorageBytes: Long?,
    val availableStorageBytes: Long?,
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val densityDpi: Int,
    val refreshRateHz: Float,
    val batteryLevelPct: Int?,
    val chargingStatus: String,
    val pluggedType: String,
    val batteryHealth: String,
    val batteryTemperatureC: Float?,
    val batteryVoltageMv: Int?,
    val batteryTechnology: String?,
    val sensors: List<SensorSpec>,
    val activeTransports: List<String>,
    val isMetered: Boolean?,
    val isValidated: Boolean?,
    val wifiStatus: String,
    val bluetoothStatus: String,
    val nfcStatus: String,
    val cellularNetworkType: String,
    val observedAtMillis: Long
)
