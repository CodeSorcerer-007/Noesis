package com.noesis.privacylens.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.noesis.privacylens.domain.logic.PermissionMatrixRow
import com.noesis.privacylens.domain.model.PermissionCategory
import com.noesis.privacylens.domain.model.PermissionGrantState
import com.noesis.privacylens.domain.model.SettingsDestination
import com.noesis.privacylens.ui.PrivacyLensUiState
import com.noesis.privacylens.ui.components.BadgeTone
import com.noesis.privacylens.ui.components.EmptyNoticeCard
import com.noesis.privacylens.ui.components.LensCard
import com.noesis.privacylens.ui.components.StatusPill

enum class PermissionViewMode(val label: String) {
    SENSITIVE("Sensitive"),
    ALL("All"),
    BACKGROUND("Background-capable"),
    RECENTLY_CHANGED("Changed in snapshots")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PermissionsExplorerScreen(
    state: PrivacyLensUiState,
    onOpenAppDetail: (String) -> Unit,
    onOpenSettings: (SettingsDestination) -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var viewMode by rememberSaveable { mutableStateOf(PermissionViewMode.SENSITIVE) }
    var selectedCategory by rememberSaveable { mutableStateOf<PermissionCategory?>(null) }
    var grantFilter by rememberSaveable { mutableStateOf<PermissionGrantState?>(null) }
    var expandedPerm by rememberSaveable { mutableStateOf<String?>(null) }

    val filtered = remember(state.permissionMatrix, search, viewMode, selectedCategory, grantFilter) {
        val q = search.trim().lowercase()
        state.permissionMatrix.filter { row ->
            val matchesQuery = q.isEmpty() ||
                row.humanName.lowercase().contains(q) ||
                row.permissionName.lowercase().contains(q) ||
                row.category.label.lowercase().contains(q)
            val matchesMode = when (viewMode) {
                PermissionViewMode.SENSITIVE -> row.isSensitive
                PermissionViewMode.ALL -> true
                PermissionViewMode.BACKGROUND -> row.isBackgroundCapable
                PermissionViewMode.RECENTLY_CHANGED -> row.changedSincePreviousSnapshot
            }
            val matchesCat = selectedCategory == null || row.category == selectedCategory
            val matchesGrant = when (grantFilter) {
                PermissionGrantState.ALLOWED -> row.allowedCount > 0
                PermissionGrantState.DENIED -> row.deniedCount > 0
                PermissionGrantState.UNKNOWN -> row.unknownCount > 0
                else -> true
            }
            matchesQuery && matchesMode && matchesCat && matchesGrant
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Permission explorer", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Permission state ≠ live usage. Inspect which visible apps declare or hold each access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = { onOpenSettings(SettingsDestination.PermissionManager) }) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("System")
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search permission or category") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                        }
                    }
                }
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PermissionViewMode.entries) { mode ->
                    FilterChip(
                        selected = viewMode == mode,
                        onClick = { viewMode = mode },
                        label = { Text(mode.label) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All categories") }
                    )
                }
                items(PermissionCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = grantFilter == null,
                    onClick = { grantFilter = null },
                    label = { Text("Any state") }
                )
                FilterChip(
                    selected = grantFilter == PermissionGrantState.ALLOWED,
                    onClick = { grantFilter = PermissionGrantState.ALLOWED },
                    label = { Text("Has Allowed") }
                )
                FilterChip(
                    selected = grantFilter == PermissionGrantState.DENIED,
                    onClick = { grantFilter = PermissionGrantState.DENIED },
                    label = { Text("Has Denied") }
                )
                FilterChip(
                    selected = grantFilter == PermissionGrantState.UNKNOWN,
                    onClick = { grantFilter = PermissionGrantState.UNKNOWN },
                    label = { Text("Has Unknown") }
                )
            }
        }

        if (filtered.isEmpty()) {
            Column(modifier = Modifier.padding(16.dp)) {
                val msg = if (viewMode == PermissionViewMode.RECENTLY_CHANGED && state.snapshots.size < 2) {
                    "At least two local Privacy Lens snapshots are needed to detect changes between scans. Enable or record snapshots in Activity or Settings."
                } else {
                    "No permissions match your active filters."
                }
                EmptyNoticeCard(title = "No matching permissions", body = msg)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.permissionName }) { row ->
                    PermissionMatrixCard(
                        row = row,
                        totalVisibleApps = state.visibleApps.size,
                        expanded = expandedPerm == row.permissionName,
                        onToggle = {
                            expandedPerm = if (expandedPerm == row.permissionName) null else row.permissionName
                        },
                        onOpenAppDetail = onOpenAppDetail,
                        onOpenSettings = { onOpenSettings(SettingsDestination.PermissionManager) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionMatrixCard(
    row: PermissionMatrixRow,
    totalVisibleApps: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenAppDetail: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val notRequestedCount = (totalVisibleApps - row.requestedCount).coerceAtLeast(0)
    LensCard(onClick = onToggle) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(row.humanName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${row.category.label} · ${row.protectionType.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(row.plainExplanation, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(label = "${row.requestedCount} requesting", tone = BadgeTone.NEUTRAL, showIcon = false)
            if (row.allowedCount > 0) {
                StatusPill(
                    label = "${row.allowedCount} allowed",
                    tone = if (row.isSensitive) BadgeTone.ATTENTION else BadgeTone.VERIFIED
                )
            }
            if (row.deniedCount > 0) {
                StatusPill(label = "${row.deniedCount} denied", tone = BadgeTone.NEUTRAL, showIcon = false)
            }
            if (row.unknownCount > 0) {
                StatusPill(label = "${row.unknownCount} unknown", tone = BadgeTone.NEUTRAL)
            }
            if (totalVisibleApps > 0) {
                StatusPill(label = "$notRequestedCount not requested", tone = BadgeTone.NEUTRAL, showIcon = false)
            }
            if (row.changedSincePreviousSnapshot) {
                StatusPill(label = "Changed since last snapshot", tone = BadgeTone.ACCENT)
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = row.permissionName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                row.versionCaveat?.let {
                    Spacer(Modifier.height(2.dp))
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))

                row.apps.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenAppDetail(entry.packageName) }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.appName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = entry.scopeLabel ?: entry.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        val tone = when (entry.grantState) {
                            PermissionGrantState.ALLOWED -> if (row.isSensitive) BadgeTone.ATTENTION else BadgeTone.VERIFIED
                            else -> BadgeTone.NEUTRAL
                        }
                        StatusPill(label = entry.grantState.label, tone = tone)
                    }
                }

                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = onOpenSettings) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Android Permission Manager")
                }
            }
        }
    }
}
