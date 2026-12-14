package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tapsight_settings")

data class AutomationSettings(
    val scanIntervalMs: Long = 750L,
    val globalCooldownMs: Long = 1400L,
    val showTapPulse: Boolean = true,
    val multiScaleMatching: Boolean = true,
    val hybridAccessibilityAssist: Boolean = false,
    val autoPauseOnTap: Boolean = false
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val SCAN_INTERVAL_MS = longPreferencesKey("scan_interval_ms")
        val GLOBAL_COOLDOWN_MS = longPreferencesKey("global_cooldown_ms")
        val SHOW_TAP_PULSE = booleanPreferencesKey("show_tap_pulse")
        val MULTI_SCALE = booleanPreferencesKey("multi_scale_matching")
        val HYBRID_ACCESSIBILITY = booleanPreferencesKey("hybrid_accessibility_assist")
        val AUTO_PAUSE_ON_TAP = booleanPreferencesKey("auto_pause_on_tap")
    }

    val settingsFlow: Flow<AutomationSettings> = context.dataStore.data.map { prefs ->
        AutomationSettings(
            scanIntervalMs = prefs[Keys.SCAN_INTERVAL_MS] ?: 750L,
            globalCooldownMs = prefs[Keys.GLOBAL_COOLDOWN_MS] ?: 1400L,
            showTapPulse = prefs[Keys.SHOW_TAP_PULSE] ?: true,
            multiScaleMatching = prefs[Keys.MULTI_SCALE] ?: true,
            hybridAccessibilityAssist = prefs[Keys.HYBRID_ACCESSIBILITY] ?: false,
            autoPauseOnTap = prefs[Keys.AUTO_PAUSE_ON_TAP] ?: false
        )
    }

    suspend fun updateScanInterval(intervalMs: Long) {
        context.dataStore.edit { it[Keys.SCAN_INTERVAL_MS] = intervalMs.coerceIn(300L, 4000L) }
    }

    suspend fun updateGlobalCooldown(cooldownMs: Long) {
        context.dataStore.edit { it[Keys.GLOBAL_COOLDOWN_MS] = cooldownMs.coerceIn(400L, 8000L) }
    }

    suspend fun setShowTapPulse(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_TAP_PULSE] = enabled }
    }

    suspend fun setMultiScaleMatching(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MULTI_SCALE] = enabled }
    }

    suspend fun setHybridAccessibilityAssist(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HYBRID_ACCESSIBILITY] = enabled }
    }

    suspend fun setAutoPauseOnTap(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_PAUSE_ON_TAP] = enabled }
    }
}
