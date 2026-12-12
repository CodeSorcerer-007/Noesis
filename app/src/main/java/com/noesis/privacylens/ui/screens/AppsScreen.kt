package com.noesis.privacylens.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.noesis.privacylens.domain.model.InstalledAppSummary
import com.noesis.privacylens.ui.PrivacyLensUiState
import com.noesis.privacylens.ui.components.AppPackageIcon
import com.noesis.privacylens.ui.components.BadgeTone
import com.noesis.privacylens.ui.components.EmptyNoticeCard
import com.noesis.privacylens.ui.components.Formatters
import com.noesis.privacylens.ui.components.LensCard
import com.noesis.privacylens.ui.components.StatusPill

enum class AppFilter(val label: String) {
    ALL("All visible"),
    USER("User-installed"),
    SYSTEM("System apps"),
    SENSITIVE("Sensitive permissions"),
    BG_LOCATION("Background location"),
    SPECIAL_ACCESS("Special access"),
    RECENTLY_USED("Recently used"),
    HIGHEST_DATA("Highest network"),
    RECENTLY_UPDATED("Recently updated")
}

enum class AppSort(val label: String) {
    NAME("App name"),
    SENSITIVE_GRANTS("Sensitive grants"),
    PERMISSION_COUNT("Requested permissions"),
    RECENTLY_USED("Recently used"),
    DATA_USAGE("Network usage"),
    RECENTLY_UPDATED("Recently updated")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(
    state: PrivacyLensUiState,
    onOpenAppDetail: (String) -> Unit,
    initialFilter: AppFilter? = null,
    onConsumeInitialFilter: () -> Unit = {}
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(AppFilter.ALL) }
    var selectedSort by rememberSaveable { mutableStateOf(AppSort.NAME) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(initialFilter) {
        if (initialFilter != null) {
            selectedFilter = initialFilter
            onConsumeInitialFilter()
        }
    }

    val filtered = remember(state.visibleApps, query, selectedFilter, selectedSort) {
        val q = query.trim().lowercase()
        state.visibleApps
            .filter { app ->
                val matchesQuery = q.isEmpty() ||
                    app.appName.lowercase().contains(q) ||
                    app.packageName.lowercase().contains(q)
                val matchesFilter = when (selectedFilter) {
                    AppFilter.ALL -> true
                    AppFilter.USER -> !app.isSystemApp
                    AppFilter.SYSTEM -> app.isSystemApp
                    AppFilter.SENSITIVE -> app.grantedSensitivePermissionCount > 0
                    AppFilter.BG_LOCATION -> app.hasBackgroundLocationGranted
                    AppFilter.SPECIAL_ACCESS -> app.specialAccesses.isNotEmpty()
                    AppFilter.RECENTLY_USED -> (app.lastTimeUsedMillis ?: 0L) > 0L
                    AppFilter.HIGHEST_DATA -> app.totalNetworkBytesOrNull() != null && (app.totalNetworkBytesOrNull() ?: 0L) > 0L
                    AppFilter.RECENTLY_UPDATED -> app.lastUpdateTimeMillis != null
                }
                matchesQuery && matchesFilter
            }
            .sortedWith(
                when (selectedSort) {
                    AppSort.NAME -> compareBy { it.appName.lowercase() }
                    AppSort.SENSITIVE_GRANTS -> compareByDescending<InstalledAppSummary> { it.grantedSensitivePermissionCount }
                        .thenBy { it.appName.lowercase() }
                    AppSort.PERMISSION_COUNT -> compareByDescending<InstalledAppSummary> { it.requestedPermissionCount }
                        .thenBy { it.appName.lowercase() }
                    AppSort.RECENTLY_USED -> compareByDescending<InstalledAppSummary> { it.lastTimeUsedMillis ?: -1L }
                        .thenBy { it.appName.lowercase() }
                    AppSort.DATA_USAGE -> compareByDescending<InstalledAppSummary> { it.totalNetworkBytesOrNull() ?: -1L }
                        .thenBy { it.appName.lowercase() }
                    AppSort.RECENTLY_UPDATED -> compareByDescending<InstalledAppSummary> { it.lastUpdateTimeMillis ?: -1L }
                        .thenBy { it.appName.lowercase() }
                }
            )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Search app name or package ID",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                        }
                    }
                }
            )

            Box {
                OutlinedButton(onClick = { sortMenuExpanded = true }) {
                    Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(selectedSort.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    AppSort.entries.forEach { sort ->
                        DropdownMenuItem(
                            text = { Text(sort.label) },
                            onClick = {
                                selectedSort = sort
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "apps_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = state.visibilityScopeLabel,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (state.hasBroadVisibility) {
                                "${filtered.size} of ${state.visibleApps.size} installed apps shown"
                            } else {
                                "${filtered.size} visible apps · Package visibility is scoped by Android <queries>"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AppFilter.entries) { filter ->
                            val needsUsage = filter == AppFilter.RECENTLY_USED || filter == AppFilter.HIGHEST_DATA
                            val label = if (needsUsage && !state.usageAccessGranted) {
                                "${filter.label} (Needs Usage Access)"
                            } else {
                                filter.label
                            }
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(key = "apps_empty") {
                    val emptyBody = if ((selectedFilter == AppFilter.RECENTLY_USED || selectedFilter == AppFilter.HIGHEST_DATA) && !state.usageAccessGranted) {
                        "Usage Access has not been granted in Android Settings, so recent usage and network totals are not available."
                    } else {
                        "No visible apps match your current search or filter."
                    }
                    EmptyNoticeCard(title = "No matching apps", body = emptyBody)
                }
            } else {
                items(filtered, key = { it.packageName }) { app ->
                    AppSummaryRow(app = app, onClick = { onOpenAppDetail(app.packageName) })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppSummaryRow(
    app: InstalledAppSummary,
    onClick: () -> Unit
) {
    LensCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppPackageIcon(packageName = app.packageName, appName = app.appName, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${app.packageName} · v${app.versionName ?: app.versionCode} · API ${app.targetSdk}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(
                label = if (app.isSystemApp) "System" else "User",
                tone = BadgeTone.NEUTRAL,
                showIcon = false
            )
            StatusPill(
                label = "${app.requestedPermissionCount} requested",
                tone = BadgeTone.NEUTRAL,
                showIcon = false
            )
            if (app.grantedSensitivePermissionCount > 0) {
                StatusPill(
                    label = "${app.grantedSensitivePermissionCount} sensitive allowed",
                    tone = BadgeTone.ATTENTION
                )
            }
            if (app.verifiedSpecialAccessCount > 0) {
                StatusPill(
                    label = "${app.verifiedSpecialAccessCount} verified special",
                    tone = BadgeTone.ACCENT
                )
            }
            if (app.lastTimeUsedMillis != null && app.lastTimeUsedMillis > 0L) {
                StatusPill(
                    label = "Used ${Formatters.formatDurationMs(app.totalForegroundTimeMillis)}",
                    tone = BadgeTone.NEUTRAL,
                    showIcon = false
                )
            }
            app.totalNetworkBytesOrNull()?.takeIf { it > 0L }?.let { bytes ->
                StatusPill(
                    label = "Net ${Formatters.formatBytes(bytes)}",
                    tone = BadgeTone.NEUTRAL,
                    showIcon = false
                )
            }
        }
    }
}

private fun InstalledAppSummary.totalNetworkBytesOrNull(): Long? {
    val parts = listOfNotNull(wifiRxBytes, wifiTxBytes, mobileRxBytes, mobileTxBytes)
    return if (parts.isEmpty()) null else parts.sum()
}
