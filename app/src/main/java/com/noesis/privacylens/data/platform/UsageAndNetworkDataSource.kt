package com.noesis.privacylens.data.platform

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import com.noesis.privacylens.domain.model.ActivityReport
import com.noesis.privacylens.domain.model.ActivityWindow
import com.noesis.privacylens.domain.model.AppNetworkStat
import com.noesis.privacylens.domain.model.AppUsageStat
import com.noesis.privacylens.domain.model.InstalledAppSummary
import com.noesis.privacylens.domain.model.UsageEventEntry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UsageAndNetworkDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        return runCatching {
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    suspend fun loadActivityReport(
        window: ActivityWindow,
        visibleApps: List<InstalledAppSummary>
    ): ActivityReport = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val start = now - window.hours * 3_600_000L
        val tzId = TimeZone.getDefault().id
        val granted = hasUsageAccess()

        if (!granted) {
            return@withContext ActivityReport(
                usageAccessGranted = false,
                window = window,
                startMillis = start,
                endMillis = now,
                timeZoneId = tzId,
                observedAtMillis = now,
                usageStats = emptyList(),
                recentEvents = emptyList(),
                networkStats = emptyList(),
                networkAvailabilityNote = "Requires Usage Access in Android Settings before Android allows reading usage or per-app network byte statistics."
            )
        }

        val nameByPkg = visibleApps.associate { it.packageName to it.appName }
        val pkgsByUid = visibleApps.groupBy { it.uid }

        val (usageStats, usageError) = queryUsageStats(window, start, now, nameByPkg)
        val recentEvents = queryRecentEvents(start, now, nameByPkg)
        val (networkStats, netNote) = queryNetworkStats(start, now, pkgsByUid)

        ActivityReport(
            usageAccessGranted = true,
            window = window,
            startMillis = start,
            endMillis = now,
            timeZoneId = tzId,
            observedAtMillis = now,
            usageStats = usageStats,
            recentEvents = recentEvents,
            networkStats = networkStats,
            networkAvailabilityNote = netNote,
            usageError = usageError
        )
    }

    private fun queryUsageStats(
        window: ActivityWindow,
        start: Long,
        end: Long,
        nameByPkg: Map<String, String>
    ): Pair<List<AppUsageStat>, String?> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyList<AppUsageStat>() to "UsageStatsManager unavailable on this device."

        return runCatching {
            val interval = when (window) {
                ActivityWindow.HOURS_24 -> UsageStatsManager.INTERVAL_DAILY
                ActivityWindow.DAYS_7 -> UsageStatsManager.INTERVAL_WEEKLY
                ActivityWindow.DAYS_30 -> UsageStatsManager.INTERVAL_MONTHLY
            }
            val raw = usm.queryUsageStats(interval, start, end).orEmpty()
            val merged = LinkedHashMap<String, Pair<Long, Long>>()
            for (stat in raw) {
                if (stat.totalTimeInForeground <= 0L && stat.lastTimeUsed <= 0L) continue
                val prev = merged[stat.packageName]
                val totalMs = (prev?.first ?: 0L) + stat.totalTimeInForeground
                val lastMs = maxOf(prev?.second ?: 0L, stat.lastTimeUsed)
                merged[stat.packageName] = totalMs to lastMs
            }

            merged.entries
                .map { (pkg, pair) ->
                    AppUsageStat(
                        packageName = pkg,
                        appName = nameByPkg[pkg] ?: pkg,
                        totalForegroundMs = pair.first,
                        lastTimeUsedMs = pair.second
                    )
                }
                .filter { it.totalForegroundMs > 0L || it.lastTimeUsedMs >= start }
                .sortedByDescending { it.totalForegroundMs } to null
        }.getOrElse { err ->
            emptyList<AppUsageStat>() to "Usage stats query failed: ${err.message ?: err.javaClass.simpleName}"
        }
    }

    private fun queryRecentEvents(
        windowStart: Long,
        end: Long,
        nameByPkg: Map<String, String>
    ): List<UsageEventEntry> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyList()
        val eventStart = maxOf(windowStart, end - 24 * 3_600_000L)
        return runCatching {
            val events = usm.queryEvents(eventStart, end) ?: return@runCatching emptyList()
            val out = mutableListOf<UsageEventEntry>()
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val label = when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> "Foreground resumed"
                    UsageEvents.Event.ACTIVITY_PAUSED -> "Foreground paused"
                    UsageEvents.Event.USER_INTERACTION -> "User interaction"
                    else -> null
                } ?: continue
                out += UsageEventEntry(
                    packageName = event.packageName,
                    appName = nameByPkg[event.packageName] ?: event.packageName,
                    eventTypeLabel = label,
                    timestampMs = event.timeStamp,
                    source = "UsageStatsManager.queryEvents"
                )
            }
            out.sortedByDescending { it.timestampMs }.take(120)
        }.getOrDefault(emptyList())
    }

    @Suppress("DEPRECATION")
    private fun queryNetworkStats(
        start: Long,
        end: Long,
        pkgsByUid: Map<Int, List<InstalledAppSummary>>
    ): Pair<List<AppNetworkStat>, String> {
        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
            ?: return emptyList<AppNetworkStat>() to "NetworkStatsManager is unavailable on this device."

        val pm = context.packageManager
        val wifiTotals = LinkedHashMap<Int, Pair<Long, Long>>()
        val mobileTotals = LinkedHashMap<Int, Pair<Long, Long>>()
        val notes = mutableListOf<String>()

        runCatching {
            val stats = nsm.querySummary(ConnectivityManager.TYPE_WIFI, null, start, end)
            stats.use { s ->
                val bucket = NetworkStats.Bucket()
                while (s.hasNextBucket()) {
                    s.getNextBucket(bucket)
                    val prev = wifiTotals[bucket.uid]
                    wifiTotals[bucket.uid] = ((prev?.first ?: 0L) + bucket.rxBytes) to
                        ((prev?.second ?: 0L) + bucket.txBytes)
                }
            }
        }.onFailure {
            notes += "Wi-Fi usage unavailable (${it.javaClass.simpleName})"
        }

        runCatching {
            val stats = nsm.querySummary(ConnectivityManager.TYPE_MOBILE, null, start, end)
            stats.use { s ->
                val bucket = NetworkStats.Bucket()
                while (s.hasNextBucket()) {
                    s.getNextBucket(bucket)
                    val prev = mobileTotals[bucket.uid]
                    mobileTotals[bucket.uid] = ((prev?.first ?: 0L) + bucket.rxBytes) to
                        ((prev?.second ?: 0L) + bucket.txBytes)
                }
            }
        }.onFailure {
            notes += "Mobile usage unavailable on this device/API without carrier ID"
        }

        val allUids = (wifiTotals.keys + mobileTotals.keys).toSet()
        val rows = allUids.mapNotNull { uid ->
            val wifi = wifiTotals[uid]
            val mobile = mobileTotals[uid]
            val total = (wifi?.first ?: 0L) + (wifi?.second ?: 0L) + (mobile?.first ?: 0L) + (mobile?.second ?: 0L)
            if (total <= 0L) return@mapNotNull null

            val visibleMatches = pkgsByUid[uid].orEmpty()
            val primaryApp = visibleMatches.firstOrNull()
            val fallbackName = when {
                uid == android.os.Process.SYSTEM_UID -> "Android System (UID 1000)"
                uid == 0 -> "Root / Kernel (UID 0)"
                visibleMatches.size > 1 -> "${primaryApp?.appName} (+${visibleMatches.size - 1} shared UID)"
                primaryApp != null -> primaryApp.appName
                else -> runCatching { pm.getNameForUid(uid) }.getOrNull() ?: "UID $uid"
            }

            AppNetworkStat(
                uid = uid,
                packageName = primaryApp?.packageName,
                appName = fallbackName,
                wifiRxBytes = wifi?.first,
                wifiTxBytes = wifi?.second,
                mobileRxBytes = mobile?.first,
                mobileTxBytes = mobile?.second
            )
        }.sortedByDescending { it.totalKnownBytes }

        val note = if (notes.isEmpty()) {
            "Android-reported byte totals via NetworkStatsManager. Byte counts do not reveal domains, URLs, or packet contents."
        } else {
            "${notes.joinToString("; ")}. Byte counts do not reveal domains, URLs, or packet contents."
        }
        return rows to note
    }
}
