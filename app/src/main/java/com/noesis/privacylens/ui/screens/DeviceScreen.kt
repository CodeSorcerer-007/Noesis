package com.noesis.privacylens.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.noesis.privacylens.domain.model.DeviceProfile
import com.noesis.privacylens.domain.model.SettingsDestination
import com.noesis.privacylens.ui.PrivacyLensUiState
import com.noesis.privacylens.ui.components.BadgeTone
import com.noesis.privacylens.ui.components.EmptyNoticeCard
import com.noesis.privacylens.ui.components.Formatters
import com.noesis.privacylens.ui.components.KeyValueRow
import com.noesis.privacylens.ui.components.LensCard
import com.noesis.privacylens.ui.components.SectionHeader
import com.noesis.privacylens.ui.components.StatusPill
import java.util.Locale

@Composable
fun DeviceScreen(
    state: PrivacyLensUiState,
    onOpenSettings: (SettingsDestination) -> Unit
) {
    val profile = state.deviceProfile
    if (profile == null) {
        Column(modifier = Modifier.padding(16.dp)) {
            EmptyNoticeCard(title = "Loading hardware profile", body = "Querying public Android device interfaces...")
        }
        return
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("System", "Battery", "Sensors", "Radios")

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        when (selectedTab) {
            0 -> SystemAndSocTab(profile)
            1 -> DisplayAndBatteryTab(profile)
            2 -> SensorsTab(profile)
            3 -> RadiosAndStorageTab(profile, onOpenSettings)
        }
    }
}

@Composable
private fun SystemAndSocTab(profile: DeviceProfile) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LensCard {
                SectionHeader("Device & OS", subtitle = "Source: android.os.Build & SystemClock")
                Spacer(Modifier.height(6.dp))
                KeyValueRow("Manufacturer", profile.manufacturer)
                KeyValueRow("Model", profile.model)
                KeyValueRow("Brand", profile.brand)
                KeyValueRow("Codename / Product", "${profile.deviceCodename} / ${profile.product}")
                KeyValueRow("Board / Hardware", "${profile.board} / ${profile.hardware}")
                KeyValueRow("Android version", "${profile.androidRelease} (API ${profile.apiLevel})")
                KeyValueRow("Build ID", profile.buildId)
                KeyValueRow("Security patch", profile.securityPatch ?: "Not exposed")
                KeyValueRow("Kernel", profile.kernelVersion ?: "Not exposed by Android")
                KeyValueRow("Uptime", Formatters.formatUptime(profile.uptimeMillis))
                KeyValueRow("64-bit runtime", if (profile.is64Bit) "Yes" else "No (32-bit)")
            }
        }

        item {
            LensCard {
                SectionHeader("CPU & SoC", subtitle = "Public sysfs & Build interfaces only")
                Spacer(Modifier.height(6.dp))
                KeyValueRow(
                    "SoC Manufacturer",
                    profile.socManufacturer ?: if (profile.apiLevel < 31) "Requires Android 12+ (API 31)" else "Not exposed by Android"
                )
                KeyValueRow(
                    "SoC Model",
                    profile.socModel ?: if (profile.apiLevel < 31) "Requires Android 12+ (API 31)" else "Not exposed by Android"
                )
                KeyValueRow("Supported ABIs", profile.supportedAbis.joinToString(", "))
                KeyValueRow("Logical CPU cores", profile.coreCount.toString())
                Spacer(Modifier.height(6.dp))
                profile.coreFrequenciesKhz.forEachIndexed { idx, khz ->
                    val label = if (khz != null) "${khz / 1000} MHz" else "Not exposed by Android"
                    KeyValueRow("Core $idx frequency", label)
                }
            }
        }

        item {
            CapacityMeterCard(
                title = "System RAM",
                subtitle = "Source: ActivityManager.MemoryInfo",
                totalBytes = profile.totalRamBytes,
                availableBytes = profile.availableRamBytes,
                extraNote = profile.lowMemory?.let { "Low memory state: ${if (it) "Yes" else "No"}" }
            )
        }
    }
}

@Composable
private fun DisplayAndBatteryTab(profile: DeviceProfile) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LensCard {
                SectionHeader("Display", subtitle = "Source: WindowMetrics / DisplayManager")
                Spacer(Modifier.height(6.dp))
                KeyValueRow("Resolution", "${profile.screenWidthPx} × ${profile.screenHeightPx} px")
                KeyValueRow("Density", "${profile.densityDpi} dpi")
                KeyValueRow("Refresh rate", String.format(Locale.US, "%.1f Hz", profile.refreshRateHz))
            }
        }
        item {
            LensCard {
                SectionHeader("Battery", subtitle = "Source: Sticky ACTION_BATTERY_CHANGED")
                Spacer(Modifier.height(6.dp))
                KeyValueRow("Charge level", profile.batteryLevelPct?.let { "$it%" } ?: "Unavailable")
                KeyValueRow("Charging status", profile.chargingStatus)
                KeyValueRow("Power source", profile.pluggedType)
                KeyValueRow("Battery health", profile.batteryHealth)
                KeyValueRow(
                    "Temperature",
                    profile.batteryTemperatureC?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Not exposed"
                )
                KeyValueRow("Voltage", profile.batteryVoltageMv?.let { "$it mV" } ?: "Not exposed")
                KeyValueRow("Technology", profile.batteryTechnology ?: "Not exposed")
            }
        }
    }
}

@Composable
private fun SensorsTab(profile: DeviceProfile) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(profile.sensors, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) profile.sensors
        else profile.sensors.filter {
            it.name.lowercase().contains(q) ||
                it.vendor.lowercase().contains(q) ||
                it.typeName.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            singleLine = true,
            placeholder = {
                Text(
                    text = "Filter sensors by name, vendor, or type",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Clear, contentDescription = "Clear filter")
                    }
                }
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "sensors_header") {
                LensCard {
                    Text("${profile.sensors.size} hardware/virtual sensors installed", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "This lists sensors installed on the device via SensorManager. It does NOT indicate whether any app is currently reading a sensor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (filtered.isEmpty()) {
                item(key = "sensors_empty") {
                    EmptyNoticeCard(title = "No matching sensors", body = "No device sensors match \"$query\".")
                }
            } else {
                items(filtered.size, key = { idx -> "${filtered[idx].name}_${filtered[idx].typeName}_$idx" }) { idx ->
                val s = filtered[idx]
                LensCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.name, style = MaterialTheme.typography.titleMedium)
                            Text("${s.vendor} · ${s.typeName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            label = if (s.isWakeUp) "Wake-up" else "Non-wake",
                            tone = BadgeTone.NEUTRAL,
                            showIcon = false
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    KeyValueRow("Version / Power", "v${s.version} · ${s.powerMa} mA")
                    KeyValueRow("Range / Resolution", "${s.maxRange} · res ${s.resolution}")
                }
            }
            }
        }
    }
}

@Composable
private fun RadiosAndStorageTab(
    profile: DeviceProfile,
    onOpenSettings: (SettingsDestination) -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LensCard {
                SectionHeader("Radios & active connectivity", subtitle = "Source: ConnectivityManager & adapters")
                Spacer(Modifier.height(6.dp))
                KeyValueRow(
                    "Active transports",
                    if (profile.activeTransports.isEmpty()) "None" else profile.activeTransports.joinToString(", ")
                )
                KeyValueRow("Metered network", profile.isMetered?.let { if (it) "Yes" else "No" } ?: "Unknown")
                KeyValueRow("Validated internet", profile.isValidated?.let { if (it) "Yes" else "No" } ?: "Unknown")
                KeyValueRow("Wi-Fi adapter", profile.wifiStatus)
                KeyValueRow("Bluetooth adapter", profile.bluetoothStatus)
                KeyValueRow("NFC adapter", profile.nfcStatus)
                KeyValueRow("Cellular", profile.cellularNetworkType)
            }
        }

        item {
            CapacityMeterCard(
                title = "Internal data storage",
                subtitle = "Source: android.os.StatFs (/data)",
                totalBytes = profile.totalStorageBytes,
                availableBytes = profile.availableStorageBytes,
                extraNote = "Third-party apps cannot read private file contents inside other apps. Open Android App Info to view per-app storage breakdown."
            )
        }

        item {
            OutlinedButton(onClick = { onOpenSettings(SettingsDestination.AppDetails(context.packageName)) }) {
                Text("Open Android App Storage / Info")
            }
        }
    }
}

@Composable
private fun CapacityMeterCard(
    title: String,
    subtitle: String,
    totalBytes: Long?,
    availableBytes: Long?,
    extraNote: String? = null
) {
    val usedBytes = if (totalBytes != null && availableBytes != null) (totalBytes - availableBytes).coerceAtLeast(0L) else null
    val ratio = if (totalBytes != null && totalBytes > 0L && usedBytes != null) {
        (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val fill = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant

    LensCard(
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = "$title: ${Formatters.formatBytes(usedBytes)} used of ${Formatters.formatBytes(totalBytes)}"
        }
    ) {
        SectionHeader(title = title, subtitle = subtitle)
        Spacer(Modifier.height(8.dp))
        if (totalBytes != null && availableBytes != null) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
            ) {
                drawRoundRect(track, cornerRadius = CornerRadius(6f, 6f), size = size)
                drawRoundRect(fill, cornerRadius = CornerRadius(6f, 6f), size = Size(size.width * ratio, size.height))
            }
            Spacer(Modifier.height(8.dp))
            KeyValueRow("Used", Formatters.formatBytes(usedBytes))
            KeyValueRow("Available", Formatters.formatBytes(availableBytes))
            KeyValueRow("Total", Formatters.formatBytes(totalBytes))
        } else {
            Text("Unavailable", style = MaterialTheme.typography.bodyMedium)
        }
        extraNote?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
