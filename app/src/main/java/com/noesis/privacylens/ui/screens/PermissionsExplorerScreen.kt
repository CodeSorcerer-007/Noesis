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
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }

    val activeFilterCount = (if (selectedCategory != null) 1 else 0) + (if (grantFilter != null) 1 else 0)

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
        // Slim pinned search + action bar leaves the majority of screen height for permission rows.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Search permission or category",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                        }
                    }
                }
            )
            FilterChip(
                selected = filtersExpanded || activeFilterCount > 0,
                onClick = { filtersExpanded = !filtersExpanded },
                leadingIcon = { Icon(Icons.Outlined.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = {
                    Text(
                        if (activeFilterCount > 0) "Filters ($activeFilterCount)" else "Filters"
                    )
                }
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "explorer_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { onOpenSettings(SettingsDestination.PermissionManager) }) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("System")
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PermissionViewMode.entries) { mode ->
                            FilterChip(
                                selected = viewMode == mode,
                                onClick = { viewMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    AnimatedVisibility(visible = filtersExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    }

                    if (!filtersExpanded && activeFilterCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            selectedCategory?.let {
                                StatusPill(label = it.label, tone = BadgeTone.ACCENT, showIcon = false)
                            }
                            grantFilter?.let {
                                StatusPill(label = "Has ${it.label}", tone = BadgeTone.ACCENT, showIcon = false)
                            }
                            TextButton(
                                onClick = {
                                    selectedCategory = null
                                    grantFilter = null
                                }
                            ) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(key = "empty_permissions") {
                    val msg = if (viewMode == PermissionViewMode.RECENTLY_CHANGED && state.snapshots.size < 2) {
                        "At least two local Privacy Lens snapshots are needed to detect changes between scans. Enable or record snapshots in Activity or Settings."
                    } else {
                        "No permissions match your active filters."
                    }
                    EmptyNoticeCard(title = "No matching permissions", body = msg)
                }
            } else {
                filtered.forEach { row ->
                    val isExpanded = expandedPerm == row.permissionName
                    item(key = row.permissionName) {
                        PermissionMatrixCard(
                            row = row,
                            totalVisibleApps = state.visibleApps.size,
                            expanded = isExpanded,
                            onToggle = {
                                expandedPerm = if (isExpanded) null else row.permissionName
                            }
                        )
                    }
                    // Render expanded app entries as lazy items so large permissions (60+ apps) never block the UI thread.
                    if (isExpanded) {
                        items(
                            items = row.apps,
                            key = { entry -> "${row.permissionName}::${entry.packageName}" }
                        ) { entry ->
                            ExpandedPermissionAppRow(
                                row = row,
                                entry = entry,
                                onOpenAppDetail = onOpenAppDetail
                            )
                        }
                        item(key = "${row.permissionName}::manage") {
                            OutlinedButton(
                                onClick = { onOpenSettings(SettingsDestination.PermissionManager) },
                                modifier = Modifier.padding(start = 8.dp, bottom = 6.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Android Permission Manager")
                            }
                        }
                    }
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
    onToggle: () -> Unit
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
                StatusPill(
                    label = "${row.unknownCount} unknown",
                    tone = BadgeTone.NEUTRAL,
                    icon = Icons.AutoMirrored.Outlined.HelpOutline
                )
            }
            if (totalVisibleApps > 0) {
                StatusPill(label = "$notRequestedCount not requested", tone = BadgeTone.NEUTRAL, showIcon = false)
            }
            if (row.changedSincePreviousSnapshot) {
                StatusPill(label = "Changed since last snapshot", tone = BadgeTone.ACCENT)
            }
        }

        if (expanded) {
            Spacer(Modifier.height(10.dp))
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
        }
    }
}

@Composable
private fun ExpandedPermissionAppRow(
    row: PermissionMatrixRow,
    entry: com.noesis.privacylens.domain.logic.AppPermissionEntry,
    onOpenAppDetail: (String) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenAppDetail(entry.packageName) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
            StatusPill(
                label = entry.grantState.label,
                tone = tone,
                showIcon = entry.grantState != PermissionGrantState.DENIED,
                icon = if (entry.grantState == PermissionGrantState.UNKNOWN) {
                    Icons.AutoMirrored.Outlined.HelpOutline
                } else {
                    null
                }
            )
        }
    }
}
