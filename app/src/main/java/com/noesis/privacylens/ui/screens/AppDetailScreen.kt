package com.noesis.privacylens.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noesis.privacylens.domain.model.AppAuditNote
import com.noesis.privacylens.domain.model.AppPermissionInfo
import com.noesis.privacylens.domain.model.CheckStatus
import com.noesis.privacylens.domain.model.InstalledAppSummary
import com.noesis.privacylens.domain.model.PermissionGrantState
import com.noesis.privacylens.domain.model.SettingsDestination
import com.noesis.privacylens.domain.model.SpecialAccessStatus
import com.noesis.privacylens.ui.components.AppPackageIcon
import com.noesis.privacylens.ui.components.BadgeTone
import com.noesis.privacylens.ui.components.EmptyNoticeCard
import com.noesis.privacylens.ui.components.Formatters
import com.noesis.privacylens.ui.components.KeyValueRow
import com.noesis.privacylens.ui.components.LensCard
import com.noesis.privacylens.ui.components.SectionHeader
import com.noesis.privacylens.ui.components.StatusPill
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppDetailScreen(
    app: InstalledAppSummary?,
    usageAccessGranted: Boolean,
    noteFlow: Flow<AppAuditNote?>,
    onBack: () -> Unit,
    onOpenSettings: (SettingsDestination) -> Unit,
    onSaveNote: (String, String) -> Unit
) {
    if (app == null) {
        Scaffold(
            modifier = Modifier.testTag("app_detail_not_found_scaffold"),
            topBar = {
                TopAppBar(
                    modifier = Modifier.testTag("app_detail_top_bar"),
                    title = { Text("App not visible") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Column(modifier = Modifier.padding(padding).padding(16.dp)) {
                EmptyNoticeCard(
                    title = "Package not visible",
                    body = "This app is either uninstalled or hidden by Android package visibility restrictions."
                )
            }
        }
        return
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Identity", "Permissions", "Special Access", "Activity", "Review")

    Scaffold(
        topBar = {
            TopAppBar(
                modifier = Modifier.testTag("app_detail_top_bar"),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppPackageIcon(packageName = app.packageName, appName = app.appName, size = 32.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = app.appName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = app.packageName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onOpenSettings(SettingsDestination.AppDetails(app.packageName)) }) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Open Android App Info")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }

            when (selectedTab) {
                0 -> IdentityTab(app, onOpenSettings)
                1 -> PermissionsTab(app, onOpenSettings)
                2 -> SpecialAccessTab(app, onOpenSettings)
                3 -> ActivityTab(app, usageAccessGranted, onOpenSettings)
                4 -> ReviewAndNotesTab(app, noteFlow, onOpenSettings, onSaveNote)
            }
        }
    }
}

@Composable
private fun IdentityTab(
    app: InstalledAppSummary,
    onOpenSettings: (SettingsDestination) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LensCard {
                SectionHeader(title = "Android-reported identity")
                Spacer(Modifier.height(6.dp))
                KeyValueRow("Package ID", app.packageName)
                KeyValueRow("Version", "${app.versionName ?: "N/A"} (${app.versionCode})")
                KeyValueRow("Target SDK", "API ${app.targetSdk}")
                KeyValueRow("Linux UID", app.uid.toString())
                KeyValueRow("App type", if (app.isSystemApp) "System / pre-installed (FLAG_SYSTEM)" else "User-installed")
                KeyValueRow("Enabled", if (app.isEnabled) "Enabled" else "Disabled")
                KeyValueRow("Installer source", app.installerPackage ?: "Not exposed by Android")
                KeyValueRow("First installed", Formatters.formatShortDate(app.firstInstallTimeMillis))
                KeyValueRow("Last updated", Formatters.formatShortDate(app.lastUpdateTimeMillis))
            }
        }
        item {
            LensCard {
                Text("Source & boundaries", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "All fields above come directly from Android PackageManager. App storage breakdown is managed in Android App Info because third-party apps cannot inspect another app's private directories.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onOpenSettings(SettingsDestination.AppPermissions(app.packageName)) }) {
                        Text("App Permissions")
                    }
                    OutlinedButton(onClick = { onOpenSettings(SettingsDestination.AppDetails(app.packageName)) }) {
                        Text("System App Info")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionsTab(
    app: InstalledAppSummary,
    onOpenSettings: (SettingsDestination) -> Unit
) {
    val grouped = remember(app.permissions) {
        app.permissions
            .groupBy { it.category }
            .entries
            .sortedBy { it.key.ordinal }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LensCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${app.requestedPermissionCount} requested · ${app.grantedSensitivePermissionCount} sensitive allowed",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "A granted permission means Android currently permits access when conditions apply—not proof that the app is actively using it right now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { onOpenSettings(SettingsDestination.AppPermissions(app.packageName)) }) {
                        Text("Edit")
                    }
                }
            }
        }

        if (grouped.isEmpty()) {
            item {
                EmptyNoticeCard(
                    title = "No declared permissions",
                    body = "This package does not declare any permissions in its manifest."
                )
            }
        } else {
            grouped.forEach { (category, perms) ->
                item(key = "cat_${category.name}") {
                    SectionHeader(
                        title = category.label,
                        subtitle = "${perms.count { it.grantState == PermissionGrantState.ALLOWED }} allowed of ${perms.size}"
                    )
                }
                items(perms, key = { "${category.name}_${it.name}" }) { perm ->
                    PermissionDetailCard(perm)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionDetailCard(perm: AppPermissionInfo) {
    val tone = when (perm.grantState) {
        PermissionGrantState.ALLOWED -> if (perm.isSensitive) BadgeTone.ATTENTION else BadgeTone.VERIFIED
        PermissionGrantState.DENIED -> BadgeTone.NEUTRAL
        PermissionGrantState.UNKNOWN, PermissionGrantState.UNSUPPORTED -> BadgeTone.NEUTRAL
    }

    LensCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = perm.humanName,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            StatusPill(
                label = perm.grantState.label,
                tone = tone,
                showIcon = perm.grantState != PermissionGrantState.DENIED
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(perm.plainExplanation, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StatusPill(label = perm.protectionType.label, tone = BadgeTone.NEUTRAL, showIcon = false)
            perm.scopeLabel?.let { StatusPill(label = it, tone = BadgeTone.ACCENT, showIcon = false) }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = perm.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        perm.versionCaveat?.let {
            Spacer(Modifier.height(2.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SpecialAccessTab(
    app: InstalledAppSummary,
    onOpenSettings: (SettingsDestination) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LensCard {
                Text("Special app access checks", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Accessibility, Device Admin, Battery Exemption, Default Roles, and Notification Listener (where readable) are verified through public APIs. Other special-access toggles are restricted for third-party inspection—use the Settings button to check or change them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (app.specialAccesses.isEmpty()) {
            item {
                EmptyNoticeCard(
                    title = "No special access declarations detected",
                    body = "This app has no enabled Accessibility/Device Admin/Default role and declares no audited special access permissions."
                )
            }
        } else {
            items(app.specialAccesses, key = { it.label }) { item ->
                SpecialAccessCard(item, onOpenSettings)
            }
        }
    }
}

@Composable
private fun SpecialAccessCard(
    item: SpecialAccessStatus,
    onOpenSettings: (SettingsDestination) -> Unit
) {
    val tone = when (item.checkStatus) {
        CheckStatus.ALLOWED -> BadgeTone.ATTENTION
        CheckStatus.DENIED -> BadgeTone.VERIFIED
        else -> BadgeTone.NEUTRAL
    }
    LensCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(item.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            StatusPill(
                label = if (item.verifiedByPublicApi) "${item.checkStatus.label} (Verified)" else "Not exposed · Declared",
                tone = tone
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(item.description, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Source: ${item.sourceNote}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { onOpenSettings(item.settingsDestination) }) {
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Open relevant Settings")
        }
    }
}

@Composable
private fun ActivityTab(
    app: InstalledAppSummary,
    usageAccessGranted: Boolean,
    onOpenSettings: (SettingsDestination) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!usageAccessGranted) {
            item {
                EmptyNoticeCard(
                    title = "Requires Usage Access",
                    body = "Grant optional Usage Access in Android Settings to inspect foreground screen-time totals and supported Wi-Fi/mobile byte totals for this app.",
                    action = {
                        Button(onClick = { onOpenSettings(SettingsDestination.UsageAccessSettings) }) {
                            Text("Grant Usage Access")
                        }
                    }
                )
            }
        } else {
            item {
                LensCard {
                    SectionHeader(
                        title = "Reported usage & network summary",
                        subtitle = "Not a live process list; byte counts do not reveal websites or content"
                    )
                    Spacer(Modifier.height(8.dp))
                    KeyValueRow(
                        "Last foreground use",
                        if ((app.lastTimeUsedMillis ?: 0L) > 0L) Formatters.formatTimestamp(app.lastTimeUsedMillis) else "No recent events returned"
                    )
                    KeyValueRow(
                        "Foreground total",
                        if ((app.totalForegroundTimeMillis ?: 0L) > 0L) Formatters.formatDurationMs(app.totalForegroundTimeMillis) else "Not reported in active window"
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    KeyValueRow("Wi-Fi received", Formatters.formatBytes(app.wifiRxBytes))
                    KeyValueRow("Wi-Fi sent", Formatters.formatBytes(app.wifiTxBytes))
                    KeyValueRow("Mobile received", Formatters.formatBytes(app.mobileRxBytes))
                    KeyValueRow("Mobile sent", Formatters.formatBytes(app.mobileTxBytes))
                }
            }
        }
    }
}

@Composable
private fun ReviewAndNotesTab(
    app: InstalledAppSummary,
    noteFlow: Flow<AppAuditNote?>,
    onOpenSettings: (SettingsDestination) -> Unit,
    onSaveNote: (String, String) -> Unit
) {
    val savedNote by noteFlow.collectAsStateWithLifecycle(initialValue = null)
    var draft by rememberSaveable(app.packageName) { mutableStateOf("") }
    LaunchedEffect(savedNote?.note) {
        if (savedNote != null && draft.isEmpty()) {
            draft = savedNote!!.note
        }
    }

    LazyColumn(
        modifier = Modifier.testTag("review_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LensCard {
                Text("Plain-language review guidance", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                val guidance = buildString {
                    if (app.hasBackgroundLocationGranted) {
                        append("• This app has background location permission. That may allow location access when the app is not visible, subject to Android's controls. Review whether 'While using the app' works for you.\n")
                    }
                    if (app.grantedSensitivePermissionCount > 0) {
                        append("• This app holds ${app.grantedSensitivePermissionCount} sensitive runtime permission(s). Granted means allowed—not proof of continuous use.\n")
                    }
                    if (app.specialAccesses.any { it.checkStatus == CheckStatus.ALLOWED }) {
                        append("• At least one verified special access or default role is active. Confirm this matches how you expect ${app.appName} to work.\n")
                    }
                    if (isEmpty()) {
                        append("No verified background-location or verified special-access trigger is active on this app in publicly readable APIs. Check Special Access or System App Info if you want deeper OS-level verification.")
                    }
                }
                Text(guidance.trim(), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { onOpenSettings(SettingsDestination.AppPermissions(app.packageName)) }) {
                    Text("Review permissions in Android Settings")
                }
            }
        }

        item {
            LensCard {
                Text("Local audit note (Keystore-encrypted)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Stored only on this phone in local Room storage; excluded from device backups.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    label = { Text("Why this app has these permissions / action items") }
                )
                savedNote?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Last saved: ${Formatters.formatTimestamp(it.updatedAtMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onSaveNote(app.packageName, draft) }) {
                    Text("Save note locally")
                }
            }
        }
    }
}
