package com.moment.app

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "moment_settings")

class MomentPreferences(private val context: Context) {
    private val dailyLimit = intPreferencesKey("daily_limit_minutes")
    private val appLimit = intPreferencesKey("per_app_limit_minutes")
    private val opensLimit = intPreferencesKey("opens_limit")
    private val darkTheme = booleanPreferencesKey("dark_theme")
    private val warnings = booleanPreferencesKey("warnings_enabled")
    private val blocking = booleanPreferencesKey("blocking_enabled")

    val settings = context.dataStore.data.map { p ->
        MomentSettings(
            dailyLimit = p[dailyLimit] ?: 300,
            appLimit = p[appLimit] ?: 45,
            opensLimit = p[opensLimit] ?: 15,
            darkTheme = p[darkTheme] ?: false,
            warnings = p[warnings] ?: true,
            blocking = p[blocking] ?: false
        )
    }

    suspend fun update(transform: (MomentSettings) -> MomentSettings) {
        context.dataStore.edit { p ->
            val old = MomentSettings(
                p[dailyLimit] ?: 300, p[appLimit] ?: 45, p[opensLimit] ?: 15,
                p[darkTheme] ?: false, p[warnings] ?: true, p[blocking] ?: false
            )
            val n = transform(old)
            p[dailyLimit] = n.dailyLimit
            p[appLimit] = n.appLimit
            p[opensLimit] = n.opensLimit
            p[darkTheme] = n.darkTheme
            p[warnings] = n.warnings
            p[blocking] = n.blocking
        }
    }
}

data class MomentSettings(
    val dailyLimit: Int = 300,
    val appLimit: Int = 45,
    val opensLimit: Int = 15,
    val darkTheme: Boolean = false,
    val warnings: Boolean = true,
    val blocking: Boolean = false
)
