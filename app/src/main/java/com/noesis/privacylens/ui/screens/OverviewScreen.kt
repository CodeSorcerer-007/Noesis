package com.noesis.privacylens.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.noesis.privacylens.domain.model.ControlStateKind
import com.noesis.privacylens.domain.model.DeviceControlItem
import com.noesis.privacylens.domain.model.PrivacyReviewItem
import com.noesis.privacylens.domain.model.ReviewCategory
import com.noesis.privacylens.domain.model.SettingsDestination
import com.noesis.privacylens.ui.PrivacyLensUiState
import com.noesis.privacylens.ui.components.BadgeTone
import com.noesis.privacylens.ui.components.Formatters
import com.noesis.privacylens.ui.components.LensCard
import com.noesis.privacylens.ui.components.SectionHeader
import com.noesis.privacylens.ui.components.StatusPill
import com.noesis.privacylens.ui.theme.LocalSemanticColors
import com.noesis.privacylens.ui.theme.TabularMetricStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverviewScreen(
    state: PrivacyLensUiState,
    onRefresh: () -> Unit,
    onDismissOnboarding: () -> Unit,
    onOpenSettings: (SettingsDestination) -> Unit,
    onOpenAppDetail: (String) -> Unit,
    onOpenAppsTab: () -> Unit,
    onOpenAppsFilter: (AppFilter) -> Unit = { onOpenAppsTab() }
) {
    var selectedReviewFilter by rememberSaveable { mutableStateOf<ReviewCategory?>(ReviewCategory.NEEDS_REVIEW) }
    var expandedControlId by rememberSaveable { mutableStateOf<String?>(null) }
    var expandedRuleKey by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val visibleAppsCount = state.visibleApps.size
    val sensitiveAppsCount = remember(state.visibleApps) {
        state.visibleApps.count { it.grantedSensitivePermissionCount > 0 }
    }
    val specialGrantsCount = remember(state.visibleApps) {
        state.visibleApps.sumOf { it.verifiedSpecialAccessCount }
    }
    val needsReviewCount = remember(state.reviewItems) {
        state.reviewItems.count { it.category == ReviewCategory.NEEDS_REVIEW }
    }
    val notCheckedCount = remember(state.reviewItems) {
        state.reviewItems.count { it.category == ReviewCategory.NOT_CHECKED }
    }

    val filteredReview = remember(state.reviewItems, selectedReviewFilter) {
        state.reviewItems.filter { item ->
            selectedReviewFilter == null || item.category == selectedReviewFilter
        }
    }

    val reviewChecklistIndex = (if (state.isRefreshing) 1 else 0) +
        (if (!state.preferences.hasSeenOnboarding) 1 else 0) +
        2 + // Summary card + Device-wide controls header
        state.deviceControls.size

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.isRefreshing) {
            item {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        if (!state.preferences.hasSeenOnboarding) {
            item {
                LensCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Welcome to Noesis · Privacy Lens",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Noesis inspects only what Android's public APIs expose on your device. It has no internet permission, sends nothing off your phone, and never guesses hidden activity. Optional Usage Access can be enabled later inside Activity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = onDismissOnboarding) {
                            Text("Got it")
                        }
                    }
                }
            }
        }

        // Top Summary Card
        item {
            val profile = state.deviceProfile
            LensCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.let { "${it.manufacturer} ${it.model}" } ?: "Scanning device...",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = profile?.let {
                                "Android ${it.androidRelease} (API ${it.apiLevel}) · Patch ${it.securityPatch ?: "Not exposed"}"
                            } ?: "Loading system profile",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh scan")
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Last scan: ${Formatters.formatTimestamp(state.lastRefreshedMillis)} · ${state.visibilityScopeLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryStatBox(
                        label = "Visible apps",
                        value = visibleAppsCount.toString(),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenAppsTab
                    )
                    SummaryStatBox(
                        label = "Sensitive grants",
                        value = sensitiveAppsCount.toString(),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenAppsFilter(AppFilter.SENSITIVE) }
                    )
                    SummaryStatBox(
                        label = "Verified special",
                        value = specialGrantsCount.toString(),
                        modifier = Modifier.weight(1f),
                        valueColor = LocalSemanticColors.current.accent,
                        onClick = { onOpenAppsFilter(AppFilter.SPECIAL_ACCESS) }
                    )
                    SummaryStatBox(
                        label = "Needs review",
                        value = needsReviewCount.toString(),
                        modifier = Modifier.weight(1f),
                        valueColor = if (needsReviewCount > 0) {
                            LocalSemanticColors.current.attention
                        } else {
                            LocalSemanticColors.current.verified
                        },
                        onClick = {
                            selectedReviewFilter = ReviewCategory.NEEDS_REVIEW
                            coroutineScope.launch {
                                listState.animateScrollToItem(reviewChecklistIndex)
                            }
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "These counts reflect publicly readable configuration states—not a malware verdict or security certification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Device-wide Privacy Controls
        item {
            SectionHeader(
                title = "Device-wide privacy controls",
                subtitle = "Tap any item for API source and Android Settings shortcut"
            )
        }

        items(state.deviceControls, key = { it.id }) { control ->
            DeviceControlCard(
                control = control,
                expanded = expandedControlId == control.id,
                onToggleExpand = {
                    expandedControlId = if (expandedControlId == control.id) null else control.id
                },
                onOpenSettings = { onOpenSettings(control.settingsDestination) }
            )
        }

        // Privacy Review Checklist
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Privacy review checklist",
                subtitle = "$needsReviewCount worth reviewing · $notCheckedCount not exposed by Android"
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = selectedReviewFilter == ReviewCategory.NEEDS_REVIEW,
                    onClick = { selectedReviewFilter = ReviewCategory.NEEDS_REVIEW },
                    label = { Text("Needs review ($needsReviewCount)") }
                )
                FilterChip(
                    selected = selectedReviewFilter == ReviewCategory.NOT_CHECKED,
                    onClick = { selectedReviewFilter = ReviewCategory.NOT_CHECKED },
                    label = { Text("Not checked ($notCheckedCount)") }
                )
                FilterChip(
                    selected = selectedReviewFilter == ReviewCategory.LOOKS_OKAY,
                    onClick = { selectedReviewFilter = ReviewCategory.LOOKS_OKAY },
                    label = { Text("Looks okay") }
                )
                FilterChip(
                    selected = selectedReviewFilter == null,
                    onClick = { selectedReviewFilter = null },
                    label = { Text("All (${state.reviewItems.size})") }
                )
            }
        }

        items(filteredReview, key = { "${it.ruleId}_${it.packageName ?: "dev"}" }) { item ->
            val key = "${item.ruleId}_${item.packageName ?: "dev"}"
            ReviewFindingCard(
                item = item,
                expanded = expandedRuleKey == key,
                onToggleExpand = { expandedRuleKey = if (expandedRuleKey == key) null else key },
                onOpenSettings = { onOpenSettings(item.settingsDestination) },
                onOpenApp = item.packageName?.let { pkg -> { onOpenAppDetail(pkg) } }
            )
        }
    }
}

@Composable
private fun SummaryStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null
) {
    LensCard(
        modifier = modifier.heightIn(min = 82.dp),
        onClick = onClick
    ) {
        Text(
            text = value,
            style = TabularMetricStyle,
            color = valueColor
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2
        )
    }
}

@Composable
private fun DeviceControlCard(
    control: DeviceControlItem,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val tone = when (control.stateKind) {
        ControlStateKind.ON -> BadgeTone.ACCENT
        ControlStateKind.OFF -> BadgeTone.VERIFIED
        ControlStateKind.UNAVAILABLE -> BadgeTone.NEUTRAL
        ControlStateKind.NEEDS_ACTION -> BadgeTone.ATTENTION
        ControlStateKind.INFO -> BadgeTone.NEUTRAL
    }

    LensCard(onClick = onToggleExpand) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = control.title,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${control.sourceInfo.freshness.label} · ${control.sourceInfo.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(
                label = control.statusLabel,
                tone = tone,
                icon = if (control.stateKind == ControlStateKind.UNAVAILABLE) {
                    Icons.AutoMirrored.Outlined.HelpOutline
                } else {
                    null
                }
            )
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse details" else "Expand details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = control.detail,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Checked: ${Formatters.formatTimestamp(control.sourceInfo.observedAtMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenSettings) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Android Settings")
                }
            }
        }
    }
}

@Composable
private fun ReviewFindingCard(
    item: PrivacyReviewItem,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenApp: (() -> Unit)?
) {
    val tone = when (item.category) {
        ReviewCategory.NEEDS_REVIEW -> BadgeTone.ATTENTION
        ReviewCategory.LOOKS_OKAY -> BadgeTone.VERIFIED
        ReviewCategory.NOT_CHECKED -> BadgeTone.NEUTRAL
    }

    LensCard(onClick = onToggleExpand) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.observedFact,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(
                label = if (item.category == ReviewCategory.NEEDS_REVIEW) "Worth reviewing" else item.category.label,
                tone = tone,
                icon = if (item.category == ReviewCategory.NOT_CHECKED) {
                    Icons.AutoMirrored.Outlined.HelpOutline
                } else {
                    null
                }
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Why it matters: ${item.plainLanguageWhy}",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "What to review: ${item.whatToReview}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Rule ${item.ruleId} v${item.ruleVersion} · Source: ${item.dataSource} · ${item.confidenceLabel} · ${Formatters.formatTimestamp(item.observedAtMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onOpenSettings) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Review in Settings")
                    }
                    if (onOpenApp != null) {
                        OutlinedButton(onClick = onOpenApp) {
                            Text("App Detail")
                        }
                    }
                }
            }
        }
    }
}
