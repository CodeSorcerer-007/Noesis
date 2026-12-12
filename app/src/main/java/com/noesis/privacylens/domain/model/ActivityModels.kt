package com.noesis.privacylens.domain.model

enum class ActivityWindow(val label: String, val hours: Int) {
    HOURS_24("Last 24 hours", 24),
    DAYS_7("Last 7 days", 168),
    DAYS_30("Last 30 days", 720)
}

data class AppUsageStat(
    val packageName: String,
    val appName: String,
    val totalForegroundMs: Long,
    val lastTimeUsedMs: Long
)

data class UsageEventEntry(
    val packageName: String,
    val appName: String,
    val eventTypeLabel: String,
    val timestampMs: Long,
    val source: String
)

data class AppNetworkStat(
    val uid: Int,
    val packageName: String?,
    val appName: String,
    val wifiRxBytes: Long?,
    val wifiTxBytes: Long?,
    val mobileRxBytes: Long?,
    val mobileTxBytes: Long?
) {
    val totalKnownBytes: Long
        get() = (wifiRxBytes ?: 0L) + (wifiTxBytes ?: 0L) + (mobileRxBytes ?: 0L) + (mobileTxBytes ?: 0L)
}

data class ActivityReport(
    val usageAccessGranted: Boolean,
    val window: ActivityWindow,
    val startMillis: Long,
    val endMillis: Long,
    val timeZoneId: String,
    val observedAtMillis: Long,
    val usageStats: List<AppUsageStat>,
    val recentEvents: List<UsageEventEntry>,
    val networkStats: List<AppNetworkStat>,
    val networkAvailabilityNote: String,
    val usageError: String? = null,
    val wifiStatsAvailable: Boolean = false,
    val mobileStatsAvailable: Boolean = false
)
