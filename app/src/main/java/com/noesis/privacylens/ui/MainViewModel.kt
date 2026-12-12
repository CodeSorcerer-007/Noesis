package com.noesis.privacylens.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noesis.privacylens.data.export.ExportFormat
import com.noesis.privacylens.data.export.ReportExporter
import com.noesis.privacylens.data.platform.SettingsNavigator
import com.noesis.privacylens.domain.logic.ExportRedactionOptions
import com.noesis.privacylens.domain.logic.ExportedPrivacyReport
import com.noesis.privacylens.domain.logic.PermissionMatrixBuilder
import com.noesis.privacylens.domain.logic.PermissionMatrixRow
import com.noesis.privacylens.domain.logic.PrivacyReviewEngine
import com.noesis.privacylens.domain.logic.ReportFormatter
import com.noesis.privacylens.domain.model.ActivityReport
import com.noesis.privacylens.domain.model.ActivityWindow
import com.noesis.privacylens.domain.model.AppAuditNote
import com.noesis.privacylens.domain.model.DeviceControlItem
import com.noesis.privacylens.domain.model.DeviceProfile
import com.noesis.privacylens.domain.model.InstalledAppSummary
import com.noesis.privacylens.domain.model.PrivacyReviewItem
import com.noesis.privacylens.domain.model.RetentionPolicy
import com.noesis.privacylens.domain.model.SettingsDestination
import com.noesis.privacylens.domain.model.SnapshotSummary
import com.noesis.privacylens.domain.model.ThemePreference
import com.noesis.privacylens.domain.model.UserPreferences
import com.noesis.privacylens.domain.repository.AppInventoryRepository
import com.noesis.privacylens.domain.repository.DeviceInfoRepository
import com.noesis.privacylens.domain.repository.LocalAuditRepository
import com.noesis.privacylens.domain.repository.UsageAndNetworkRepository
import com.noesis.privacylens.worker.SnapshotWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class ShareFile(val uri: Uri, val mimeType: String) : UiEvent
}

data class PrivacyLensUiState(
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val lastRefreshedMillis: Long? = null,
    val visibilityScopeLabel: String = "",
    val hasBroadVisibility: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val deviceProfile: DeviceProfile? = null,
    val deviceControls: List<DeviceControlItem> = emptyList(),
    val visibleApps: List<InstalledAppSummary> = emptyList(),
    val permissionMatrix: List<PermissionMatrixRow> = emptyList(),
    val reviewItems: List<PrivacyReviewItem> = emptyList(),
    val activityWindow: ActivityWindow = ActivityWindow.HOURS_24,
    val activityReport: ActivityReport? = null,
    val preferences: UserPreferences = UserPreferences(),
    val snapshots: List<SnapshotSummary> = emptyList()
)

@HiltViewModel
class MainViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val deviceInfoRepository: DeviceInfoRepository,
    private val appInventoryRepository: AppInventoryRepository,
    private val usageAndNetworkRepository: UsageAndNetworkRepository,
    private val localAuditRepository: LocalAuditRepository,
    private val reportExporter: ReportExporter
) : ViewModel() {

    private val _coreState = MutableStateFlow(
        PrivacyLensUiState(
            visibilityScopeLabel = appInventoryRepository.visibilityScopeLabel,
            hasBroadVisibility = appInventoryRepository.hasBroadVisibility
        )
    )

    val uiState: StateFlow<PrivacyLensUiState> = combine(
        _coreState,
        localAuditRepository.preferencesFlow,
        localAuditRepository.snapshotsFlow
    ) { core, prefs, snapshots ->
        core.copy(
            preferences = prefs,
            snapshots = snapshots,
            lastRefreshedMillis = core.lastRefreshedMillis ?: prefs.lastRefreshMillis
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = _coreState.value
    )

    private val _events = MutableSharedFlow<UiEvent>()
    val events = _events.asSharedFlow()

    init {
        refreshAll(forcePackageReload = true)
    }

    fun refreshAll(forcePackageReload: Boolean = true) {
        viewModelScope.launch {
            _coreState.update {
                it.copy(
                    isRefreshing = true,
                    errorMessage = null
                )
            }
            runCatching {
                coroutineScope {
                    val profileDef = async { deviceInfoRepository.getDeviceProfile() }
                    val controlsDef = async { deviceInfoRepository.getDeviceControls() }
                    val appsDef = async { appInventoryRepository.getVisibleApps(forceRefresh = forcePackageReload) }
                    val prevGrantsDef = async { localAuditRepository.getPreviousSnapshotPermissionGrants() }

                    val profile = profileDef.await()
                    val controls = controlsDef.await()
                    val baseApps = appsDef.await()
                    val prevGrants = prevGrantsDef.await()

                    val window = _coreState.value.activityWindow
                    val activity = usageAndNetworkRepository.getActivityReport(window, baseApps)
                    val now = System.currentTimeMillis()
                    val (enrichedApps, review, matrix) = withContext(Dispatchers.Default) {
                        val enriched = enrichAppsWithActivity(baseApps, activity)
                        val eval = PrivacyReviewEngine.evaluate(
                            apps = enriched,
                            controls = controls,
                            usageAccessGranted = activity.usageAccessGranted,
                            observedAtMillis = now
                        )
                        val builtMatrix = PermissionMatrixBuilder.build(enriched, prevGrants)
                        Triple(enriched, eval, builtMatrix)
                    }

                    localAuditRepository.setLastRefreshMillis(now)

                    _coreState.update {
                        it.copy(
                            isInitialLoading = false,
                            isRefreshing = false,
                            lastRefreshedMillis = now,
                            usageAccessGranted = activity.usageAccessGranted,
                            deviceProfile = profile,
                            deviceControls = controls,
                            visibleApps = enrichedApps,
                            permissionMatrix = matrix,
                            reviewItems = review,
                            activityReport = activity
                        )
                    }
                }
            }.onFailure { err ->
                _coreState.update {
                    it.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
                        errorMessage = err.message ?: "Unable to complete device scan."
                    )
                }
            }
        }
    }

    fun onAppResumed() {
        appInventoryRepository.invalidateCache()
        refreshAll(forcePackageReload = true)
    }

    fun selectActivityWindow(window: ActivityWindow) {
        _coreState.update { it.copy(activityWindow = window) }
        viewModelScope.launch {
            val baseApps = _coreState.value.visibleApps
            val activity = usageAndNetworkRepository.getActivityReport(window, baseApps)
            val enriched = withContext(Dispatchers.Default) {
                enrichAppsWithActivity(baseApps, activity)
            }
            _coreState.update {
                it.copy(
                    usageAccessGranted = activity.usageAccessGranted,
                    activityReport = activity,
                    visibleApps = enriched
                )
            }
        }
    }

    fun openSettings(destination: SettingsDestination) {
        val result = SettingsNavigator.open(context, destination)
        if (!result.launched) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Unavailable shortcut. ${result.fallbackInstruction}"))
            }
        }
    }

    fun markOnboardingSeen() {
        viewModelScope.launch { localAuditRepository.setOnboardingSeen() }
    }

    fun setSnapshotsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localAuditRepository.setSnapshotsEnabled(enabled)
            SnapshotWorker.syncSchedule(context, enabled)
            if (enabled) {
                val apps = _coreState.value.visibleApps
                if (apps.isNotEmpty()) {
                    runCatching {
                        localAuditRepository.captureSnapshot(apps, _coreState.value.visibilityScopeLabel)
                    }.onSuccess {
                        _events.emit(UiEvent.ShowMessage("Local snapshots enabled. First Privacy Lens snapshot recorded."))
                    }.onFailure { err ->
                        localAuditRepository.setSnapshotsEnabled(false)
                        SnapshotWorker.syncSchedule(context, false)
                        _events.emit(UiEvent.ShowMessage("Keystore encryption failed; snapshot not stored (${err.message ?: "error"})."))
                    }
                }
            }
        }
    }

    fun captureSnapshotNow() {
        viewModelScope.launch {
            if (uiState.value.preferences.retentionPolicy == RetentionPolicy.OFF) {
                _events.emit(
                    UiEvent.ShowMessage(
                        "Local history retention is Off. Choose 7 days, 30 days, 90 days, or Until deleted in Settings first."
                    )
                )
                return@launch
            }
            val apps = _coreState.value.visibleApps
            runCatching {
                localAuditRepository.captureSnapshot(apps, _coreState.value.visibilityScopeLabel)
                val prevGrants = localAuditRepository.getPreviousSnapshotPermissionGrants()
                withContext(Dispatchers.Default) {
                    PermissionMatrixBuilder.build(apps, prevGrants)
                }
            }.onSuccess { builtMatrix ->
                _coreState.update {
                    it.copy(permissionMatrix = builtMatrix)
                }
                _events.emit(UiEvent.ShowMessage("Recorded local Privacy Lens snapshot (${apps.size} visible apps)."))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage("Snapshot failed: Keystore encryption unavailable (${err.message ?: "error"})."))
            }
        }
    }

    fun setRetentionPolicy(policy: RetentionPolicy) {
        viewModelScope.launch {
            localAuditRepository.setRetentionPolicy(policy)
            localAuditRepository.purgeExpiredSnapshots()
            if (policy == RetentionPolicy.OFF) {
                localAuditRepository.setSnapshotsEnabled(false)
                SnapshotWorker.syncSchedule(context, false)
            }
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { localAuditRepository.setThemePreference(theme) }
    }

    fun observeNoteForApp(packageName: String): Flow<AppAuditNote?> =
        localAuditRepository.observeNoteForApp(packageName)

    fun saveAuditNote(packageName: String, note: String) {
        viewModelScope.launch {
            runCatching {
                localAuditRepository.saveAuditNote(packageName, note)
            }.onSuccess {
                val msg = if (note.isBlank()) "Cleared encrypted local note." else "Saved encrypted local note."
                _events.emit(UiEvent.ShowMessage(msg))
            }.onFailure {
                _events.emit(UiEvent.ShowMessage("Unable to encrypt note via Android Keystore; note was not saved."))
            }
        }
    }

    fun buildExportPreview(options: ExportRedactionOptions): ExportedPrivacyReport {
        val state = uiState.value
        return ReportFormatter.buildReport(
            generatedAtMillis = System.currentTimeMillis(),
            visibilityScopeLabel = state.visibilityScopeLabel,
            deviceProfile = state.deviceProfile,
            controls = state.deviceControls,
            reviewItems = state.reviewItems,
            apps = state.visibleApps,
            options = options
        )
    }

    fun exportToUri(uri: Uri, report: ExportedPrivacyReport, format: ExportFormat) {
        viewModelScope.launch {
            runCatching {
                reportExporter.exportToUri(uri, report, format)
            }.onSuccess {
                _events.emit(UiEvent.ShowMessage("Saved ${format.label} report locally."))
            }.onFailure {
                _events.emit(UiEvent.ShowMessage("Export failed: ${it.message ?: "Unknown error"}"))
            }
        }
    }

    fun shareReport(report: ExportedPrivacyReport, format: ExportFormat) {
        viewModelScope.launch {
            runCatching {
                val uri = reportExporter.writeTempExportForShare(report, format)
                _events.emit(UiEvent.ShareFile(uri, format.mimeType))
            }.onFailure {
                _events.emit(UiEvent.ShowMessage("Unable to prepare share file: ${it.message}"))
            }
        }
    }

    fun deleteAllLocalData() {
        viewModelScope.launch {
            SnapshotWorker.syncSchedule(context, false)
            localAuditRepository.deleteAllLocalData()
            _events.emit(UiEvent.ShowMessage("Deleted all local snapshots, notes, and cached exports."))
        }
    }

    private fun enrichAppsWithActivity(
        apps: List<InstalledAppSummary>,
        report: ActivityReport
    ): List<InstalledAppSummary> {
        if (!report.usageAccessGranted) {
            return apps.map {
                it.copy(
                    lastTimeUsedMillis = null,
                    totalForegroundTimeMillis = null,
                    wifiRxBytes = null,
                    wifiTxBytes = null,
                    mobileRxBytes = null,
                    mobileTxBytes = null
                )
            }
        }
        val usageByPkg = report.usageStats.associateBy { it.packageName }
        val netByUid = report.networkStats.associateBy { it.uid }
        return apps.map { app ->
            val u = usageByPkg[app.packageName]
            val n = netByUid[app.uid]
            app.copy(
                lastTimeUsedMillis = u?.lastTimeUsedMs,
                totalForegroundTimeMillis = u?.totalForegroundMs,
                wifiRxBytes = if (report.wifiStatsAvailable) (n?.wifiRxBytes ?: 0L) else null,
                wifiTxBytes = if (report.wifiStatsAvailable) (n?.wifiTxBytes ?: 0L) else null,
                mobileRxBytes = if (report.mobileStatsAvailable) (n?.mobileRxBytes ?: 0L) else null,
                mobileTxBytes = if (report.mobileStatsAvailable) (n?.mobileTxBytes ?: 0L) else null
            )
        }
    }
}
