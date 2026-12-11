package com.noesis.privacylens.domain.model

enum class AvailabilityState {
    SUPPORTED,
    SUPPORTED_WITH_ACCESS,
    DEVICE_OR_API_DEPENDENT,
    UNAVAILABLE,
    DENIED
}

enum class MetricFreshness(val label: String) {
    LIVE("Live"),
    RECENT("Recent"),
    HISTORICAL("Historical"),
    AGGREGATE("Aggregate"),
    ESTIMATE("Estimate"),
    STATIC("System build"),
    UNAVAILABLE("Unavailable")
}

enum class CheckStatus(val label: String) {
    ALLOWED("Allowed"),
    DENIED("Denied"),
    NOT_REQUESTED("Not requested"),
    UNKNOWN("Unknown"),
    UNSUPPORTED("Unsupported"),
    NEEDS_REVIEW("Needs review")
}

data class DataSourceInfo(
    val source: String,
    val freshness: MetricFreshness,
    val observedAtMillis: Long,
    val scopeNote: String? = null
)
