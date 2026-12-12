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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.noesis.privacylens.domain.model.ActivityReport
import com.noesis.privacylens.domain.model.ActivityWindow
import com.noesis.privacylens.domain.model.AppNetworkStat
import com.noesis.privacylens.domain.model.AppUsageStat
import com.noesis.privacylens.domain.model.SettingsDestination
import com.noesis.privacylens.ui.PrivacyLensUiState
import com.noesis.privacylens.ui.components.BadgeTone
import com.noesis.privacylens.ui.components.EmptyNoticeCard
import com.noesis.privacylens.ui.components.Formatters
import com.noesis.privacylens.ui.components.LensCard
import com.noesis.privacylens.ui.components.SectionHeader
import com.noesis.privacylens.ui.components.StatusPill

@Composable
fun ActivityScreen(
    state: PrivacyLensUiState,
    onSelectWindow: (ActivityWindow) -> Unit,
    onOpenSettings: (SettingsDestination) -> Unit,
    onOpenAppDetail: (String) -> Unit,
    onCaptureSnapshotNow: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Usage", "Network", "Snapshots")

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
            0 -> UsageActivityPane(state, onSelectWindow, onOpenSettings, onOpenAppDetail)
            1 -> NetworkActivityPane(state, onSelectWindow, onOpenSettings, onOpenAppDetail)
            2 -> TimelineAndSnapshotsPane(state, onOpenSettings, onCaptureSnapshotNow)
        }
    }
}

@Composable
private fun UsageActivityPane(
    state: PrivacyLensUiState,
    onSelectWindow: (ActivityWindow) -> Unit,
    onOpenSettings: (SettingsDestination) -> Unit,
    onOpenAppDetail: (String) -> Unit
) {
    val report = state.activityReport
    val stats = report?.usageStats.orEmpty()
    val duplicateNames = remember(stats) {
        stats.groupingBy { it.appName }.eachCount().filterValues { it > 1 }.keys
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!state.usageAccessGranted) {
            item {
                LensCard {
                    Text("Optional Usage Access required", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Why it is needed: Android locks app usage statistics and per-app network byte counters behind Usage Access.\n" +
                            "What stays on your phone: All data stays local; Noesis has no internet permission.\n" +
                            "How to revoke: Turn off Noesis in Android Usage Access settings anytime.\n" +
                            "Without it: Device specs, visible app inventory, permissions, and review rules remain fully usable.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { onOpenSettings(SettingsDestination.UsageAccessSettings) }) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Usage Access Settings")
                    }
                }
            }
            return@LazyColumn
        }

        item {
            WindowSelectorCard(report, state.activityWindow, onSelectWindow)
        }

        item {
            LensCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Usage statistics from UsageStatsManager — NOT a live running process list. A recent timestamp does not prove an app is running right now.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (!report?.usageError.isNullOrBlank()) {
            item {
                EmptyNoticeCard(title = "Usage query issue", body = report.usageError.orEmpty())
            }
        } else if (stats.isEmpty()) {
            item {
                EmptyNoticeCard(
                    title = "No usage events returned",
                    body = "Android returned no foreground usage records for this window. Note: empty results do not prove an app was never used."
                )
            }
        } else {
            item {
                UsageBarChartCard(stats.take(6), duplicateNames)
            }
            item {
                SectionHeader(
                    title = "Screen time by app",
                    subtitle = "${stats.size} apps with reported foreground time"
                )
            }
            items(stats.take(40), key = { it.packageName }) { item ->
                val displayName = formatDisambiguatedAppLabel(item.appName, item.packageName, duplicateNames)
                LensCard(onClick = { onOpenAppDetail(item.packageName) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "Last foreground: ${Formatters.formatTimestamp(item.lastTimeUsedMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(label = Formatters.formatDurationMs(item.totalForegroundMs), tone = BadgeTone.ACCENT)
                    }
                }
            }

            val events = report?.recentEvents.orEmpty()
            if (events.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Recent usage events (last 24h)",
                        subtitle = "Source: UsageStatsManager.queryEvents"
                    )
                }
                items(events.take(25), key = { "${it.packageName}_${it.timestampMs}_${it.eventTypeLabel}" }) { ev ->
                    LensCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.appName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(ev.eventTypeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = Formatters.formatTimestamp(ev.timestampMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageBarChartCard(
    topStats: List<AppUsageStat>,
    duplicateNames: Set<String>
) {
    val maxMs = topStats.maxOfOrNull { it.totalForegroundMs }?.coerceAtLeast(1L) ?: 1L
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val summaryText = topStats.joinToString {
        val label = formatDisambiguatedAppLabel(it.appName, it.packageName, duplicateNames)
        "$label ${Formatters.formatDurationMs(it.totalForegroundMs)}"
    }

    LensCard(
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = "Top foreground usage chart: $summaryText"
        }
    ) {
        Text("Top foreground time (minutes / hours)", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        topStats.forEach { stat ->
            val ratio = (stat.totalForegroundMs.toFloat() / maxMs.toFloat()).coerceIn(0.03f, 1f)
            val label = formatDisambiguatedAppLabel(stat.appName, stat.packageName, duplicateNames)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(124.dp)
                )
                Spacer(Modifier.width(8.dp))
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                ) {
                    drawRoundRect(
                        color = trackColor,
                        cornerRadius = CornerRadius(6f, 6f),
                        size = size
                    )
                    drawRoundRect(
                        color = barColor,
                        cornerRadius = CornerRadius(6f, 6f),
                        size = Size(width = size.width * ratio, height = size.height)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Formatters.formatDurationMs(stat.totalForegroundMs),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun NetworkActivityPane(
    state: PrivacyLensUiState,
    onSelectWindow: (ActivityWindow) -> Unit,
    onOpenSettings: (SettingsDestination) -> Unit,
    onOpenAppDetail: (String) -> Unit
) {
    val report = state.activityReport
    val netStats = report?.networkStats.orEmpty()
    val duplicateNetNames = remember(netStats) {
        netStats.groupingBy { it.appName }.eachCount().filterValues { it > 1 }.keys
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!state.usageAccessGranted) {
            item {
                EmptyNoticeCard(
                    title = "Requires Usage Access",
                    body = "Android's NetworkStatsManager requires Usage Access before third-party apps can view per-UID Wi-Fi or mobile byte totals.",
                    action = {
                        Button(onClick = { onOpenSettings(SettingsDestination.UsageAccessSettings) }) {
                            Text("Grant Usage Access")
                        }
                    }
                )
            }
        } else {
            item {
                WindowSelectorCard(report, state.activityWindow, onSelectWindow)
            }
            item {
                LensCard {
                    Text("Android-reported network usage statistics", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = report?.networkAvailabilityNote
                            ?: "Byte totals do not reveal domains, URLs, or packet contents.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (netStats.isEmpty()) {
                item {
                    EmptyNoticeCard(
                        title = "No network byte totals returned",
                        body = "Android returned no non-zero traffic buckets for this period, or carrier/device restrictions blocked mobile bucket queries."
                    )
                }
            } else {
                item { NetworkBarChartCard(netStats.take(6), duplicateNetNames) }
                items(netStats.take(50), key = { it.uid }) { stat ->
                    val displayName = formatDisambiguatedAppLabel(stat.appName, stat.packageName, duplicateNetNames)
                    LensCard(
                        onClick = stat.packageName?.let { pkg -> { onOpenAppDetail(pkg) } }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "Wi-Fi: ↓ ${Formatters.formatBytes(stat.wifiRxBytes)} · ↑ ${Formatters.formatBytes(stat.wifiTxBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Mobile: ↓ ${Formatters.formatBytes(stat.mobileRxBytes)} · ↑ ${Formatters.formatBytes(stat.mobileTxBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(label = Formatters.formatBytes(stat.totalKnownBytes), tone = BadgeTone.ACCENT)
                        }
                    }
                }
            }
        }

        item {
            LensCard {
                Text("About optional local VPN monitoring", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Noesis intentionally ships verified Android NetworkStatsManager totals instead of a local VpnService packet interceptor. Because Android allows only one active VPN at a time and userspace TCP/IP forwarding without a dedicated native tunnel engine risks breaking IPv6, DoH/DoT, or battery life, Noesis never interferes with your connectivity or active VPN.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NetworkBarChartCard(
    topStats: List<AppNetworkStat>,
    duplicateNames: Set<String>
) {
    val maxBytes = topStats.maxOfOrNull { it.totalKnownBytes }?.coerceAtLeast(1L) ?: 1L
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val summary = topStats.joinToString {
        val label = formatDisambiguatedAppLabel(it.appName, it.packageName, duplicateNames)
        "$label ${Formatters.formatBytes(it.totalKnownBytes)}"
    }

    LensCard(
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = "Top network byte totals chart: $summary"
        }
    ) {
        Text("Top Android-reported network totals (bytes)", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        topStats.forEach { stat ->
            val ratio = (stat.totalKnownBytes.toFloat() / maxBytes.toFloat()).coerceIn(0.03f, 1f)
            val label = formatDisambiguatedAppLabel(stat.appName, stat.packageName, duplicateNames)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(124.dp)
                )
                Spacer(Modifier.width(8.dp))
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                ) {
                    drawRoundRect(trackColor, cornerRadius = CornerRadius(6f, 6f), size = size)
                    drawRoundRect(barColor, cornerRadius = CornerRadius(6f, 6f), size = Size(size.width * ratio, size.height))
                }
                Spacer(Modifier.width(8.dp))
                Text(Formatters.formatBytes(stat.totalKnownBytes), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun TimelineAndSnapshotsPane(
    state: PrivacyLensUiState,
    onOpenSettings: (SettingsDestination) -> Unit,
    onCaptureSnapshotNow: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LensCard {
                Text("Android Privacy Dashboard vs. Noesis", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Android's built-in Privacy Dashboard records system-level camera, microphone, and location access timelines, but Android does not grant ordinary third-party apps access to read that full timeline. Noesis never fabricates historical access events from current permissions.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(10.dp))
                Button(onClick = { onOpenSettings(SettingsDestination.PrivacyDashboard) }) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Android Privacy Dashboard")
                }
            }
        }

        item {
            LensCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Privacy Lens snapshots (local)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Records snapshots of visible permission & special-access states at scan time. Cannot detect changes made and reverted between snapshots.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = onCaptureSnapshotNow) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Capture")
                    }
                }
            }
        }

        if (state.snapshots.isEmpty()) {
            item {
                EmptyNoticeCard(
                    title = "No Privacy Lens snapshots yet",
                    body = "Tap Capture above or enable periodic local snapshots in Settings to compare permission changes over time.",
                    icon = Icons.Outlined.History
                )
            }
        } else {
            items(state.snapshots, key = { it.id }) { snap ->
                LensCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = Formatters.formatTimestamp(snap.capturedAtMillis),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${snap.sourceLabel} · ${snap.visibilityScopeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = "${snap.visibleAppsCount} apps",
                            tone = BadgeTone.NEUTRAL,
                            showIcon = false
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${snap.sensitiveAppsCount} apps with sensitive grants · ${snap.verifiedSpecialAccessCount} verified special-access grants",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun WindowSelectorCard(
    report: ActivityReport?,
    selectedWindow: ActivityWindow,
    onSelectWindow: (ActivityWindow) -> Unit
) {
    LensCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActivityWindow.entries.forEach { w ->
                FilterChip(
                    selected = selectedWindow == w,
                    onClick = { onSelectWindow(w) },
                    label = {
                        Text(
                            text = w.label.removePrefix("Last "),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                )
            }
        }
        if (report != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Range: ${Formatters.formatTimestamp(report.startMillis)} -> ${Formatters.formatTimestamp(report.endMillis)} (${report.timeZoneId})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Refreshed: ${Formatters.formatTimestamp(report.observedAtMillis)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

internal fun formatDisambiguatedAppLabel(
    appName: String,
    packageName: String?,
    duplicateNames: Set<String>
): String {
    if (packageName.isNullOrBlank() || appName !in duplicateNames) return appName
    val suffix = packageName.substringAfterLast('.').ifBlank { packageName }
    return "$appName ($suffix)"
}
