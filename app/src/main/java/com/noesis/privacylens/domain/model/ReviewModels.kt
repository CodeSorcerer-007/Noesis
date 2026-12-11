package com.noesis.privacylens.domain.model

enum class ReviewCategory(val label: String) {
    NEEDS_REVIEW("Needs review"),
    LOOKS_OKAY("Looks okay"),
    NOT_CHECKED("Not checked")
}

data class PrivacyReviewItem(
    val ruleId: String,
    val ruleVersion: String,
    val title: String,
    val category: ReviewCategory,
    val observedFact: String,
    val packageName: String?,
    val appName: String?,
    val dataSource: String,
    val observedAtMillis: Long,
    val plainLanguageWhy: String,
    val whatToReview: String,
    val settingsDestination: SettingsDestination,
    val confidenceLabel: String
)
