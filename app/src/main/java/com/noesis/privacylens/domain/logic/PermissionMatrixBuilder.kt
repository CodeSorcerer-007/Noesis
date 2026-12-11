package com.noesis.privacylens.domain.logic

import com.noesis.privacylens.domain.model.AppPermissionInfo
import com.noesis.privacylens.domain.model.InstalledAppSummary
import com.noesis.privacylens.domain.model.PermissionCategory
import com.noesis.privacylens.domain.model.PermissionGrantState
import com.noesis.privacylens.domain.model.PermissionProtectionType

data class AppPermissionEntry(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val grantState: PermissionGrantState,
    val scopeLabel: String?
)

data class PermissionMatrixRow(
    val permissionName: String,
    val humanName: String,
    val plainExplanation: String,
    val category: PermissionCategory,
    val protectionType: PermissionProtectionType,
    val isSensitive: Boolean,
    val isBackgroundCapable: Boolean,
    val versionCaveat: String?,
    val apps: List<AppPermissionEntry>,
    val requestedCount: Int,
    val allowedCount: Int,
    val deniedCount: Int,
    val unknownCount: Int,
    val changedSincePreviousSnapshot: Boolean = false
)

object PermissionMatrixBuilder {

    fun build(
        apps: List<InstalledAppSummary>,
        previousSnapshotGrantsByPkg: Map<String, Set<String>> = emptyMap()
    ): List<PermissionMatrixRow> {
        val grouped = linkedMapOf<String, MutableList<Pair<InstalledAppSummary, AppPermissionInfo>>>()
        for (app in apps) {
            for (perm in app.permissions) {
                grouped.getOrPut(perm.name) { mutableListOf() }.add(app to perm)
            }
        }

        return grouped.entries.map { (permName, pairs) ->
            val rep = pairs.first().second
            val entries = pairs.map { (app, perm) ->
                AppPermissionEntry(
                    packageName = app.packageName,
                    appName = app.appName,
                    isSystemApp = app.isSystemApp,
                    grantState = perm.grantState,
                    scopeLabel = perm.scopeLabel
                )
            }.sortedWith(compareBy<AppPermissionEntry> { it.grantState.ordinal }.thenBy { it.appName.lowercase() })

            val changed = if (previousSnapshotGrantsByPkg.isEmpty()) {
                false
            } else {
                entries.any { entry ->
                    val prev = previousSnapshotGrantsByPkg[entry.packageName]
                    if (prev == null) {
                        false
                    } else {
                        val wasGranted = permName in prev
                        val isGranted = entry.grantState == PermissionGrantState.ALLOWED
                        wasGranted != isGranted
                    }
                }
            }

            PermissionMatrixRow(
                permissionName = permName,
                humanName = rep.humanName,
                plainExplanation = rep.plainExplanation,
                category = rep.category,
                protectionType = rep.protectionType,
                isSensitive = pairs.any { it.second.isSensitive },
                isBackgroundCapable = pairs.any { it.second.isBackgroundCapable },
                versionCaveat = rep.versionCaveat,
                apps = entries,
                requestedCount = entries.size,
                allowedCount = entries.count { it.grantState == PermissionGrantState.ALLOWED },
                deniedCount = entries.count { it.grantState == PermissionGrantState.DENIED },
                unknownCount = entries.count {
                    it.grantState == PermissionGrantState.UNKNOWN || it.grantState == PermissionGrantState.UNSUPPORTED
                },
                changedSincePreviousSnapshot = changed
            )
        }.sortedWith(
            compareByDescending<PermissionMatrixRow> { it.isSensitive }
                .thenByDescending { it.allowedCount }
                .thenByDescending { it.requestedCount }
                .thenBy { it.humanName.lowercase() }
        )
    }
}
