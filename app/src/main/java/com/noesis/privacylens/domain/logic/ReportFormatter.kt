package com.noesis.privacylens.domain.logic

import com.noesis.privacylens.domain.model.DeviceControlItem
import com.noesis.privacylens.domain.model.DeviceProfile
import com.noesis.privacylens.domain.model.InstalledAppSummary
import com.noesis.privacylens.domain.model.PermissionGrantState
import com.noesis.privacylens.domain.model.PrivacyReviewItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class ExportRedactionOptions(
    val redactPackageIds: Boolean = false,
    val redactAppNames: Boolean = false,
    val redactDeviceIdentifiers: Boolean = false
)

@Serializable
data class ExportedPrivacyReport(
    val generatedAtIso: String,
    val appVisibilityScope: String,
    val deviceSummary: ExportedDeviceSummary,
    val deviceControls: List<ExportedControl>,
    val reviewFindings: List<ExportedReviewItem>,
    val visibleApps: List<ExportedAppSummary>
)

@Serializable
data class ExportedDeviceSummary(
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val apiLevel: Int,
    val securityPatch: String,
    val buildId: String
)

@Serializable
data class ExportedControl(
    val title: String,
    val status: String,
    val source: String
)

@Serializable
data class ExportedReviewItem(
    val ruleId: String,
    val category: String,
    val title: String,
    val app: String?,
    val observedFact: String,
    val dataSource: String
)

@Serializable
data class ExportedAppSummary(
    val appName: String,
    val packageId: String,
    val isSystemApp: Boolean,
    val targetSdk: Int,
    val grantedSensitivePermissions: List<String>
)

object ReportFormatter {

    private val json = Json { prettyPrint = true }
    private val timeFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(ZoneId.systemDefault())

    fun buildReport(
        generatedAtMillis: Long,
        visibilityScopeLabel: String,
        deviceProfile: DeviceProfile?,
        controls: List<DeviceControlItem>,
        reviewItems: List<PrivacyReviewItem>,
        apps: List<InstalledAppSummary>,
        options: ExportRedactionOptions
    ): ExportedPrivacyReport {
        val pkgAliases = apps.mapIndexed { idx, app ->
            app.packageName to "pkg-${idx + 1}"
        }.toMap()
        val appAliases = apps.mapIndexed { idx, app ->
            app.packageName to "App #${idx + 1}"
        }.toMap()

        fun maskAppName(pkg: String?, rawName: String?): String? {
            if (rawName == null) return null
            if (!options.redactAppNames) return rawName
            return pkg?.let { appAliases[it] } ?: "[Redacted App]"
        }

        fun maskPackage(pkg: String): String =
            if (options.redactPackageIds) pkgAliases[pkg] ?: "[Redacted Package]" else pkg

        val deviceSummary = ExportedDeviceSummary(
            manufacturer = if (options.redactDeviceIdentifiers) "[Redacted]" else (deviceProfile?.manufacturer ?: "Unavailable"),
            model = if (options.redactDeviceIdentifiers) "[Redacted]" else (deviceProfile?.model ?: "Unavailable"),
            androidRelease = deviceProfile?.androidRelease ?: "Unavailable",
            apiLevel = deviceProfile?.apiLevel ?: 0,
            securityPatch = deviceProfile?.securityPatch ?: "Not exposed",
            buildId = if (options.redactDeviceIdentifiers) "[Redacted]" else (deviceProfile?.buildId ?: "Unavailable")
        )

        return ExportedPrivacyReport(
            generatedAtIso = timeFormatter.format(Instant.ofEpochMilli(generatedAtMillis)),
            appVisibilityScope = visibilityScopeLabel,
            deviceSummary = deviceSummary,
            deviceControls = controls.map {
                ExportedControl(title = it.title, status = it.statusLabel, source = it.sourceInfo.source)
            },
            reviewFindings = reviewItems.map { item ->
                val maskedFact = if (options.redactPackageIds && item.packageName != null) {
                    item.observedFact.replace(item.packageName, maskPackage(item.packageName))
                } else {
                    item.observedFact
                }
                ExportedReviewItem(
                    ruleId = item.ruleId,
                    category = item.category.label,
                    title = if (options.redactAppNames && item.appName != null) {
                        item.title.replace(item.appName, maskAppName(item.packageName, item.appName)!!)
                    } else {
                        item.title
                    },
                    app = maskAppName(item.packageName, item.appName),
                    observedFact = maskedFact,
                    dataSource = item.dataSource
                )
            },
            visibleApps = apps.map { app ->
                ExportedAppSummary(
                    appName = maskAppName(app.packageName, app.appName) ?: "[Redacted App]",
                    packageId = maskPackage(app.packageName),
                    isSystemApp = app.isSystemApp,
                    targetSdk = app.targetSdk,
                    grantedSensitivePermissions = app.permissions
                        .filter { it.isSensitive && it.grantState == PermissionGrantState.ALLOWED }
                        .map { it.humanName }
                )
            }
        )
    }

    fun toJson(report: ExportedPrivacyReport): String = json.encodeToString(report)

    fun toHumanText(report: ExportedPrivacyReport): String = buildString {
        appendLine("Noesis · Privacy Lens Local Report")
        appendLine("Generated: ${report.generatedAtIso}")
        appendLine("Inventory Scope: ${report.appVisibilityScope}")
        appendLine()
        appendLine("=== Device ===")
        appendLine("Device: ${report.deviceSummary.manufacturer} ${report.deviceSummary.model}")
        appendLine("Android: ${report.deviceSummary.androidRelease} (API ${report.deviceSummary.apiLevel})")
        appendLine("Security Patch: ${report.deviceSummary.securityPatch}")
        appendLine("Build ID: ${report.deviceSummary.buildId}")
        appendLine()
        appendLine("=== Device Privacy Controls (${report.deviceControls.size}) ===")
        report.deviceControls.forEach {
            appendLine("- ${it.title}: ${it.status} [Source: ${it.source}]")
        }
        appendLine()
        appendLine("=== Review Checklist (${report.reviewFindings.size}) ===")
        report.reviewFindings.forEach {
            appendLine("- [${it.category}] ${it.title}")
            appendLine("  Fact: ${it.observedFact} (${it.dataSource})")
        }
        appendLine()
        appendLine("=== Visible Apps (${report.visibleApps.size}) ===")
        report.visibleApps.forEach { app ->
            val kind = if (app.isSystemApp) "System" else "User"
            val sens = if (app.grantedSensitivePermissions.isEmpty()) {
                "None granted"
            } else {
                app.grantedSensitivePermissions.joinToString(", ")
            }
            appendLine("- ${app.appName} (${app.packageId}) [$kind, API ${app.targetSdk}]: $sens")
        }
    }
}
