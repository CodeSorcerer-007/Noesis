package com.noesis.privacylens.domain.repository

import com.noesis.privacylens.domain.model.ActivityReport
import com.noesis.privacylens.domain.model.ActivityWindow
import com.noesis.privacylens.domain.model.AppAuditNote
import com.noesis.privacylens.domain.model.DeviceControlItem
import com.noesis.privacylens.domain.model.DeviceProfile
import com.noesis.privacylens.domain.model.InstalledAppSummary
import com.noesis.privacylens.domain.model.RetentionPolicy
import com.noesis.privacylens.domain.model.SnapshotSummary
import com.noesis.privacylens.domain.model.ThemePreference
import com.noesis.privacylens.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface DeviceInfoRepository {
    suspend fun getDeviceProfile(): DeviceProfile
    suspend fun getDeviceControls(): List<DeviceControlItem>
}

interface AppInventoryRepository {
    val visibilityScopeLabel: String
    val hasBroadVisibility: Boolean
    suspend fun getVisibleApps(forceRefresh: Boolean = false): List<InstalledAppSummary>
    suspend fun getAppDetail(packageName: String): InstalledAppSummary?
    fun invalidateCache()
}

interface UsageAndNetworkRepository {
    fun hasUsageAccess(): Boolean
    suspend fun getActivityReport(
        window: ActivityWindow,
        visibleApps: List<InstalledAppSummary>
    ): ActivityReport
}

interface LocalAuditRepository {
    val preferencesFlow: Flow<UserPreferences>
    val snapshotsFlow: Flow<List<SnapshotSummary>>
    fun observeNoteForApp(packageName: String): Flow<AppAuditNote?>
    suspend fun getPreviousSnapshotPermissionGrants(): Map<String, Set<String>>
    suspend fun setOnboardingSeen()
    suspend fun setSnapshotsEnabled(enabled: Boolean)
    suspend fun setRetentionPolicy(policy: RetentionPolicy)
    suspend fun setThemePreference(theme: ThemePreference)
    suspend fun setLastRefreshMillis(epochMillis: Long)
    suspend fun saveAuditNote(packageName: String, note: String)
    suspend fun captureSnapshot(
        apps: List<InstalledAppSummary>,
        visibilityScopeLabel: String
    ): SnapshotSummary
    suspend fun purgeExpiredSnapshots()
    suspend fun deleteAllLocalData()
}
