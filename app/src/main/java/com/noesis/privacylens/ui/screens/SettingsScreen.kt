package com.noesis.privacylens.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.noesis.privacylens.data.export.ExportFormat
import com.noesis.privacylens.domain.logic.ExportRedactionOptions
import com.noesis.privacylens.domain.logic.ExportedPrivacyReport
import com.noesis.privacylens.domain.logic.ReportFormatter
import com.noesis.privacylens.domain.model.CheckStatus
import com.noesis.privacylens.domain.model.RetentionPolicy
import com.noesis.privacylens.domain.model.SettingsDestination
import com.noesis.privacylens.domain.model.ThemePreference
import com.noesis.privacylens.ui.PrivacyLensUiState
import com.noesis.privacylens.ui.components.BadgeTone
import com.noesis.privacylens.ui.components.Formatters
import com.noesis.privacylens.ui.components.LensCard
import com.noesis.privacylens.ui.components.SectionHeader
import com.noesis.privacylens.ui.components.StatusPill

private enum class DocSheetType(val title: String) {
    PRIVACY_POLICY("What stays on your phone & Privacy Policy"),
    CAPABILITY_MATRIX("Android Capability Matrix"),
    THREAT_MODEL("Security & Threat Model"),
    LIMITATIONS("Known Android & OEM Limitations")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: PrivacyLensUiState,
    onRefresh: () -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onSetSnapshotsEnabled: (Boolean) -> Unit,
    onCaptureSnapshotNow: () -> Unit,
    onSetRetention: (RetentionPolicy) -> Unit,
    onOpenSettings: (SettingsDestination) -> Unit,
    onBuildExportPreview: (ExportRedactionOptions) -> ExportedPrivacyReport,
    onSaveExportUri: (android.net.Uri, ExportedPrivacyReport, ExportFormat) -> Unit,
    onShareExport: (ExportedPrivacyReport, ExportFormat) -> Unit,
    onDeleteAllData: () -> Unit
) {
    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var openDocSheet by rememberSaveable { mutableStateOf<DocSheetType?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LensCard {
                SectionHeader(
                    title = "Scan & appearance",
                    subtitle = "Last scan: ${Formatters.formatTimestamp(state.lastRefreshedMillis)}"
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onRefresh) {
                    Text("Refresh all device & permission data")
                }
                Spacer(Modifier.height(10.dp))
                Text("Theme", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemePreference.entries.forEach { pref ->
                        FilterChip(
                            selected = state.preferences.themePreference == pref,
                            onClick = { onSetTheme(pref) },
                            label = { Text(pref.label) }
                        )
                    }
                }
            }
        }

        // Permissions & access checklist (exact Section 4.6 states)
        item {
            LensCard {
                SectionHeader(
                    title = "Permissions & access checklist",
                    subtitle = "Noesis requests only minimal permissions; core screens work without optional access"
                )
                Spacer(Modifier.height(8.dp))
                ChecklistRow(
                    title = "Internet permission",
                    detail = "Intentionally omitted from manifest — enforced offline by Android",
                    status = CheckStatus.NOT_REQUESTED,
                    tone = BadgeTone.VERIFIED
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                ChecklistRow(
                    title = "Package visibility",
                    detail = state.visibilityScopeLabel,
                    status = if (state.hasBroadVisibility) CheckStatus.ALLOWED else CheckStatus.NEEDS_REVIEW,
                    tone = BadgeTone.ACCENT
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                ChecklistRow(
                    title = "Usage Access (optional)",
                    detail = "Enables screen time & supported network totals",
                    status = if (state.usageAccessGranted) CheckStatus.ALLOWED else CheckStatus.DENIED,
                    tone = if (state.usageAccessGranted) BadgeTone.VERIFIED else BadgeTone.NEUTRAL,
                    actionLabel = if (state.usageAccessGranted) "Manage" else "Grant",
                    onAction = { onOpenSettings(SettingsDestination.UsageAccessSettings) }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                ChecklistRow(
                    title = "Local VPN network monitor",
                    detail = "Not bundled (requires reliable full packet stack without breaking active VPNs)",
                    status = CheckStatus.UNSUPPORTED,
                    tone = BadgeTone.NEUTRAL
                )
            }
        }

        // Local history & retention
        item {
            LensCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .toggleable(
                            value = state.preferences.snapshotsEnabled,
                            onValueChange = onSetSnapshotsEnabled,
                            role = Role.Switch
                        )
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Periodic local snapshots", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Saves Keystore-encrypted Privacy Lens snapshots once every 24h while battery is healthy. Off by default.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = state.preferences.snapshotsEnabled,
                        onCheckedChange = null
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text("Local history retention", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RetentionPolicy.entries.forEach { policy ->
                        FilterChip(
                            selected = state.preferences.retentionPolicy == policy,
                            onClick = { onSetRetention(policy) },
                            label = { Text(policy.label) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onCaptureSnapshotNow) {
                    Text("Record snapshot now (${state.snapshots.size} saved)")
                }
            }
        }

        // Export & Delete
        item {
            LensCard {
                SectionHeader(
                    title = "Your data & export",
                    subtitle = "Generate on-device JSON, Plain Text, or PDF with optional redaction"
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showExportDialog = true }) {
                        Text("Export my report")
                    }
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete all data")
                    }
                }
            }
        }

        // Transparency docs
        item {
            LensCard {
                SectionHeader(title = "Transparency & architecture docs")
                Spacer(Modifier.height(6.dp))
                DocSheetType.entries.forEach { doc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { openDocSheet = doc }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(doc.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            text = "Read",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        ExportPreviewDialog(
            onDismiss = { showExportDialog = false },
            onBuildPreview = onBuildExportPreview,
            onSaveUri = { uri, report, fmt ->
                onSaveExportUri(uri, report, fmt)
                showExportDialog = false
            },
            onShare = { report, fmt ->
                onShareExport(report, fmt)
                showExportDialog = false
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete all local data?") },
            text = {
                Text("This permanently deletes all saved Privacy Lens snapshots, encrypted app audit notes, and temporary export files on this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllData()
                        showDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    openDocSheet?.let { doc ->
        val codeBg = MaterialTheme.colorScheme.surfaceVariant
        val formattedDoc = remember(doc, codeBg) {
            formatDocInlineCode(docContent(doc), codeBg)
        }
        AlertDialog(
            onDismissRequest = { openDocSheet = null },
            title = { Text(doc.title) },
            text = {
                Text(
                    text = formattedDoc,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = { openDocSheet = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun ChecklistRow(
    title: String,
    detail: String,
    status: CheckStatus,
    tone: BadgeTone,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            StatusPill(label = status.label, tone = tone)
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportPreviewDialog(
    onDismiss: () -> Unit,
    onBuildPreview: (ExportRedactionOptions) -> ExportedPrivacyReport,
    onSaveUri: (android.net.Uri, ExportedPrivacyReport, ExportFormat) -> Unit,
    onShare: (ExportedPrivacyReport, ExportFormat) -> Unit
) {
    var format by rememberSaveable { mutableStateOf(ExportFormat.JSON) }
    var redactPkg by rememberSaveable { mutableStateOf(false) }
    var redactApp by rememberSaveable { mutableStateOf(false) }
    var redactDevice by rememberSaveable { mutableStateOf(false) }

    val options = ExportRedactionOptions(redactPkg, redactApp, redactDevice)
    val report = remember(options) { onBuildPreview(options) }
    val previewSnippet = remember(report, format) {
        val full = when (format) {
            ExportFormat.JSON -> ReportFormatter.toJson(report)
            ExportFormat.TEXT, ExportFormat.PDF -> ReportFormatter.toHumanText(report)
        }
        full.lines().take(24).joinToString("\n") + "\n... (${report.visibleApps.size} apps total)"
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(format.mimeType)
    ) { uri ->
        if (uri != null) {
            onSaveUri(uri, report, format)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Preview & Export Report") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Format", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormat.entries.forEach { f ->
                        FilterChip(
                            selected = format == f,
                            onClick = { format = f },
                            label = { Text(f.label) }
                        )
                    }
                }

                Text("Redaction options", style = MaterialTheme.typography.labelMedium)
                RedactionCheckboxRow(
                    label = "Redact package IDs",
                    checked = redactPkg,
                    onCheckedChange = { redactPkg = it }
                )
                RedactionCheckboxRow(
                    label = "Redact app names",
                    checked = redactApp,
                    onCheckedChange = { redactApp = it }
                )
                RedactionCheckboxRow(
                    label = "Redact device model & build ID",
                    checked = redactDevice,
                    onCheckedChange = { redactDevice = it }
                )

                Text("Preview of included content:", style = MaterialTheme.typography.labelMedium)
                LensCard {
                    Text(
                        text = previewSnippet,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { onShare(report, format) }) {
                    Text("Share")
                }
                Button(onClick = {
                    createDocumentLauncher.launch("noesis-privacy-report.${format.extension}")
                }) {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun docContent(type: DocSheetType): String = when (type) {
    DocSheetType.PRIVACY_POLICY -> """
        What stays on your phone:
        • Noesis requests ZERO network permissions (android.permission.INTERNET is absent from the app manifest).
        • No account, sign-in, analytics SDK, crash tracker, ad ID, or telemetry endpoint exists.
        • All app inventories, permissions, usage totals, and audit notes stay inside app-private storage.
        • Sensitive local audit notes and snapshot permission lists are encrypted with an Android Keystore AES-256-GCM key and excluded from Android Auto Backup and Device Transfer.
        • Reports are exported ONLY when you explicitly preview and trigger Save or Share.
    """.trimIndent()

    DocSheetType.CAPABILITY_MATRIX -> """
        • Supported (no special access): Device hardware/OS/display/battery/sensors (`Build`, `ActivityManager`, `StatFs`, `SensorManager`), Location/Wi-Fi/BT/NFC/Airplane/Battery Saver/Data Saver/VPN transport/Dev options, visible app metadata & runtime permission grant states, Accessibility enabled services, Device Admin, Battery exemption, Default roles.
        • Supported with user access: App foreground usage (`UsageStatsManager`), recent usage events, and supported Wi-Fi/mobile byte totals (`NetworkStatsManager`) after granting Usage Access.
        • Device / API dependent: SoC manufacturer/model (API 31+), Sensor Privacy toggle support (API 31+), per-core CPU frequencies (often blocked by SELinux on modern devices), Notification Listener enabled state, mobile network buckets without carrier ID.
        • Not possible for ordinary apps: Reading another app's private files/HTTPS payloads, proving active real-time permission usage from grants alone, reading Android's full Privacy Dashboard timeline, inspecting Hotspot state, or toggling system settings silently.
    """.trimIndent()

    DocSheetType.THREAT_MODEL -> """
        • Local device compromise: If an attacker unlocks the device or gains root/ADB debugging access, local storage boundaries weaken; Noesis uses Android Keystore AES-GCM for persisted notes/snapshot permission maps and keeps android:allowBackup="false".
        • Exported reports: Exported JSON/Text/PDF files leave app-private storage once saved/shared; use redaction checkboxes before sharing externally.
        • Backups: Excluded via backup_rules.xml and data_extraction_rules.xml.
        • Screenshots & shoulder surfing: Keep sensitive apps reviewed locally; never treat "Looks okay" as malware clearance.
        • Network exfiltration: Mitigated by omitting INTERNET permission completely.
    """.trimIndent()

    DocSheetType.LIMITATIONS -> """
        • Play-scoped vs. Full build variants: On Android 11+, package visibility restricts apps unless `QUERY_ALL_PACKAGES` is declared; the `scoped` flavor shows apps matched by `<queries>`, while `full` audits all installed packages.
        • Granted permission ≠ active usage: A granted Camera or Location permission means Android permits access under policy—not that the app is recording right now.
        • Special access for other apps: Android restricts reading other apps' Overlay, Write Settings, Install Unknown Apps, and All Files toggles; Noesis marks those 'Not exposed' and routes you to Android Settings.
        • CPU frequencies & camera/mic toggle state: Modern Android hides per-core sysfs or sensor-mute state from third-party apps.
    """.trimIndent()
}

@Composable
private fun RedactionCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                role = Role.Checkbox
            )
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

internal fun formatDocInlineCode(raw: String, codeBackground: Color): AnnotatedString {
    return buildAnnotatedString {
        var idx = 0
        while (idx < raw.length) {
            val open = raw.indexOf('`', startIndex = idx)
            if (open < 0) {
                append(raw.substring(idx))
                break
            }
            val close = raw.indexOf('`', startIndex = open + 1)
            if (close < 0) {
                append(raw.substring(idx))
                break
            }
            if (open > idx) {
                append(raw.substring(idx, open))
            }
            withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    background = codeBackground
                )
            ) {
                append(raw.substring(open + 1, close))
            }
            idx = close + 1
        }
    }
}
