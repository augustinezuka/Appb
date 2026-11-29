package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "forgeapk_settings")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val autoBuildsGlobalEnabled: Boolean = true,
    val backgroundSyncEnabled: Boolean = true,
    val autoDownloadApks: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val selectedRepoId: Long = -1L,
    val lastSyncTimestamp: Long = 0L
)

class AppPreferences(private val context: Context) {

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
        val theme = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.SYSTEM)
        UserSettings(
            themeMode = theme,
            autoBuildsGlobalEnabled = prefs[KEY_AUTO_BUILDS_GLOBAL] ?: true,
            backgroundSyncEnabled = prefs[KEY_BACKGROUND_SYNC] ?: true,
            autoDownloadApks = prefs[KEY_AUTO_DOWNLOAD_APKS] ?: true,
            notificationsEnabled = prefs[KEY_NOTIFICATIONS_ENABLED] ?: true,
            selectedRepoId = prefs[KEY_SELECTED_REPO_ID] ?: -1L,
            lastSyncTimestamp = prefs[KEY_LAST_SYNC_TS] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setAutoBuildsGlobal(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_BUILDS_GLOBAL] = enabled }
    }

    suspend fun setBackgroundSync(enabled: Boolean) {
        context.dataStore.edit { it[KEY_BACKGROUND_SYNC] = enabled }
    }

    suspend fun setAutoDownloadApks(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_DOWNLOAD_APKS] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setSelectedRepoId(repoId: Long) {
        context.dataStore.edit { it[KEY_SELECTED_REPO_ID] = repoId }
    }

    suspend fun setLastSyncTimestamp(timestamp: Long) {
        context.dataStore.edit { it[KEY_LAST_SYNC_TS] = timestamp }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_AUTO_BUILDS_GLOBAL = booleanPreferencesKey("auto_builds_global")
        private val KEY_BACKGROUND_SYNC = booleanPreferencesKey("background_sync")
        private val KEY_AUTO_DOWNLOAD_APKS = booleanPreferencesKey("auto_download_apks")
        private val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val KEY_SELECTED_REPO_ID = longPreferencesKey("selected_repo_id")
        private val KEY_LAST_SYNC_TS = longPreferencesKey("last_sync_ts")
    }
}
