package com.noesis.privacylens.data.repository

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.noesis.privacylens.data.export.ReportExporter
import com.noesis.privacylens.data.local.AppAuditNoteEntity
import com.noesis.privacylens.data.local.AppSnapshotStateEntity
import com.noesis.privacylens.data.local.AuditDao
import com.noesis.privacylens.data.local.AuditSnapshotEntity
import com.noesis.privacylens.data.local.CryptoManager
import com.noesis.privacylens.data.local.PreferencesStore
import com.noesis.privacylens.data.platform.AppInventoryDataSource
import com.noesis.privacylens.data.platform.DeviceInfoDataSource
import com.noesis.privacylens.data.platform.UsageAndNetworkDataSource
import com.noesis.privacylens.ui.components.AppIconCache
import com.noesis.privacylens.domain.model.ActivityReport
import com.noesis.privacylens.domain.model.ActivityWindow
import com.noesis.privacylens.domain.model.AppAuditNote
import com.noesis.privacylens.domain.model.DeviceControlItem
import com.noesis.privacylens.domain.model.DeviceProfile
import com.noesis.privacylens.domain.model.InstalledAppSummary
import com.noesis.privacylens.domain.model.PermissionGrantState
import com.noesis.privacylens.domain.model.RetentionPolicy
import com.noesis.privacylens.domain.model.SnapshotSummary
import com.noesis.privacylens.domain.model.ThemePreference
import com.noesis.privacylens.domain.model.UserPreferences
import com.noesis.privacylens.domain.repository.AppInventoryRepository
import com.noesis.privacylens.domain.repository.DeviceInfoRepository
import com.noesis.privacylens.domain.repository.LocalAuditRepository
import com.noesis.privacylens.domain.repository.UsageAndNetworkRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceInfoRepositoryImpl @Inject constructor(
    private val dataSource: DeviceInfoDataSource
) : DeviceInfoRepository {
    override suspend fun getDeviceProfile(): DeviceProfile = dataSource.loadDeviceProfile()
    override suspend fun getDeviceControls(): List<DeviceControlItem> = dataSource.loadDeviceControls()
}

@Singleton
class AppInventoryRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
    private val dataSource: AppInventoryDataSource
) : AppInventoryRepository {

    private val mutex = Mutex()
    @Volatile
    private var cachedApps: List<InstalledAppSummary>? = null

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        invalidateCache()
                    }
                },
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
        }
    }

    override val visibilityScopeLabel: String
        get() = dataSource.visibilityScopeLabel

    override val hasBroadVisibility: Boolean
        get() = dataSource.hasBroadVisibility

    override suspend fun getVisibleApps(forceRefresh: Boolean): List<InstalledAppSummary> = mutex.withLock {
        val current = cachedApps
        if (!forceRefresh && current != null) return@withLock current
        val loaded = dataSource.loadVisibleApps()
        cachedApps = loaded
        loaded
    }

    override suspend fun getAppDetail(packageName: String): InstalledAppSummary? {
        val apps = getVisibleApps(forceRefresh = false)
        return apps.firstOrNull { it.packageName == packageName }
            ?: getVisibleApps(forceRefresh = true).firstOrNull { it.packageName == packageName }
    }

    override fun invalidateCache() {
        cachedApps = null
        AppIconCache.clear()
    }
}

@Singleton
class UsageAndNetworkRepositoryImpl @Inject constructor(
    private val dataSource: UsageAndNetworkDataSource
) : UsageAndNetworkRepository {
    override fun hasUsageAccess(): Boolean = dataSource.hasUsageAccess()
    override suspend fun getActivityReport(
        window: ActivityWindow,
        visibleApps: List<InstalledAppSummary>
    ): ActivityReport = dataSource.loadActivityReport(window, visibleApps)
}

@Singleton
class LocalAuditRepositoryImpl @Inject constructor(
    private val auditDao: AuditDao,
    private val preferencesStore: PreferencesStore,
    private val cryptoManager: CryptoManager,
    private val reportExporter: ReportExporter
) : LocalAuditRepository {

    override val preferencesFlow: Flow<UserPreferences> = preferencesStore.preferencesFlow

    override val snapshotsFlow: Flow<List<SnapshotSummary>> = auditDao.observeSnapshots().map { list ->
        list.map {
            SnapshotSummary(
                id = it.id,
                capturedAtMillis = it.capturedAtMillis,
                visibleAppsCount = it.visibleAppsCount,
                sensitiveAppsCount = it.sensitiveAppsCount,
                verifiedSpecialAccessCount = it.verifiedSpecialAccessCount,
                visibilityScopeLabel = it.visibilityScopeLabel
            )
        }
    }

    override fun observeNoteForApp(packageName: String): Flow<AppAuditNote?> =
        auditDao.observeNote(packageName).map { entity ->
            entity?.let {
                AppAuditNote(
                    packageName = it.packageName,
                    note = cryptoManager.decrypt(it.encryptedNote),
                    updatedAtMillis = it.updatedAtMillis
                )
            }
        }

    override suspend fun getPreviousSnapshotPermissionGrants(): Map<String, Set<String>> {
        val latestTwo = auditDao.getLatestTwoSnapshots()
        if (latestTwo.size < 2) return emptyMap()
        val previousSnapshot = latestTwo[1]
        val states = auditDao.getStatesForSnapshot(previousSnapshot.id)
        return states.associate { row ->
            val decrypted = cryptoManager.decrypt(row.encryptedGrantedPerms)
            val perms = decrypted.split(',').filter { it.isNotBlank() }.toSet()
            row.packageName to perms
        }
    }

    override suspend fun setOnboardingSeen() = preferencesStore.setOnboardingSeen()

    override suspend fun setSnapshotsEnabled(enabled: Boolean) = preferencesStore.setSnapshotsEnabled(enabled)

    override suspend fun setRetentionPolicy(policy: RetentionPolicy) = preferencesStore.setRetentionPolicy(policy)

    override suspend fun setThemePreference(theme: ThemePreference) = preferencesStore.setThemePreference(theme)

    override suspend fun setLastRefreshMillis(epochMillis: Long) = preferencesStore.setLastRefreshMillis(epochMillis)

    override suspend fun saveAuditNote(packageName: String, note: String) {
        val trimmed = note.trim()
        if (trimmed.isEmpty()) {
            auditDao.deleteNote(packageName)
        } else {
            auditDao.upsertNote(
                AppAuditNoteEntity(
                    packageName = packageName,
                    encryptedNote = cryptoManager.encrypt(trimmed),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun captureSnapshot(
        apps: List<InstalledAppSummary>,
        visibilityScopeLabel: String
    ): SnapshotSummary {
        val now = System.currentTimeMillis()
        val sensitiveCount = apps.count { it.grantedSensitivePermissionCount > 0 }
        val specialCount = apps.sumOf { it.verifiedSpecialAccessCount }
        val entity = AuditSnapshotEntity(
            capturedAtMillis = now,
            visibleAppsCount = apps.size,
            sensitiveAppsCount = sensitiveCount,
            verifiedSpecialAccessCount = specialCount,
            visibilityScopeLabel = visibilityScopeLabel
        )
        val id = auditDao.insertSnapshotWithStates(entity) { snapshotId ->
            apps.map { app ->
                val granted = app.permissions
                    .filter { it.grantState == PermissionGrantState.ALLOWED }
                    .joinToString(",") { it.name }
                AppSnapshotStateEntity(
                    snapshotId = snapshotId,
                    packageName = app.packageName,
                    encryptedGrantedPerms = cryptoManager.encrypt(granted)
                )
            }
        }
        purgeExpiredSnapshots()
        return SnapshotSummary(
            id = id,
            capturedAtMillis = now,
            visibleAppsCount = apps.size,
            sensitiveAppsCount = sensitiveCount,
            verifiedSpecialAccessCount = specialCount,
            visibilityScopeLabel = visibilityScopeLabel
        )
    }

    override suspend fun purgeExpiredSnapshots() {
        val policy = preferencesStore.preferencesFlow.first().retentionPolicy
        when (policy) {
            RetentionPolicy.OFF -> auditDao.deleteAllSnapshots()
            RetentionPolicy.UNTIL_DELETED -> Unit
            RetentionPolicy.DAYS_7,
            RetentionPolicy.DAYS_30,
            RetentionPolicy.DAYS_90 -> {
                val cutoff = System.currentTimeMillis() - policy.days * 86_400_000L
                auditDao.deleteSnapshotsBefore(cutoff)
            }
        }
    }

    override suspend fun deleteAllLocalData() {
        auditDao.deleteAllSnapshots()
        auditDao.deleteAllNotes()
        preferencesStore.resetAll()
        reportExporter.clearCachedExports()
    }
}
