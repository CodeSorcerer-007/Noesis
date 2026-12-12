package com.noesis.privacylens.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.noesis.privacylens.domain.model.RetentionPolicy
import com.noesis.privacylens.domain.model.ThemePreference
import com.noesis.privacylens.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "noesis_privacy_prefs")

@Singleton
class PreferencesStore @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private object Keys {
        val HAS_SEEN_ONBOARDING = booleanPreferencesKey("has_seen_onboarding")
        val SNAPSHOTS_ENABLED = booleanPreferencesKey("snapshots_enabled")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val THEME_PREF = stringPreferencesKey("theme_pref")
        val LAST_REFRESH_MILLIS = longPreferencesKey("last_refresh_millis")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val themeName = prefs[Keys.THEME_PREF]
        val theme = ThemePreference.entries.firstOrNull { it.name == themeName } ?: ThemePreference.SYSTEM
        UserPreferences(
            hasSeenOnboarding = prefs[Keys.HAS_SEEN_ONBOARDING] ?: false,
            snapshotsEnabled = prefs[Keys.SNAPSHOTS_ENABLED] ?: false,
            retentionPolicy = RetentionPolicy.fromDays(prefs[Keys.RETENTION_DAYS] ?: RetentionPolicy.DAYS_30.days),
            themePreference = theme,
            lastRefreshMillis = prefs[Keys.LAST_REFRESH_MILLIS]
        )
    }

    suspend fun setOnboardingSeen() {
        context.dataStore.edit { it[Keys.HAS_SEEN_ONBOARDING] = true }
    }

    suspend fun setSnapshotsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SNAPSHOTS_ENABLED] = enabled }
    }

    suspend fun setRetentionPolicy(policy: RetentionPolicy) {
        context.dataStore.edit { it[Keys.RETENTION_DAYS] = policy.days }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.dataStore.edit { it[Keys.THEME_PREF] = theme.name }
    }

    suspend fun setLastRefreshMillis(epochMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_REFRESH_MILLIS] = epochMillis }
    }

    suspend fun resetAll() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.SNAPSHOTS_ENABLED)
            prefs.remove(Keys.RETENTION_DAYS)
            prefs.remove(Keys.LAST_REFRESH_MILLIS)
        }
    }
}
