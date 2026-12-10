package com.example.core.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.chronicleDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "chronicle_settings"
)

data class AppPreferencesState(
    val language: AppLanguage = AppLanguage.RU,
    val autosaveEnabled: Boolean = true,
    val autosaveIntervalSeconds: Int = 5,
    val defaultModelId: String = "gemini-2.5-flash",
    val defaultStreamingEnabled: Boolean = true,
    val defaultContextReserveRatio: Float = 0.2f,
    val showSplashScreen: Boolean = true,
    val compactArchiveCards: Boolean = false,
    val selectedWorldSessionId: String? = null
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val AUTOSAVE_ENABLED = booleanPreferencesKey("autosave_enabled")
        val AUTOSAVE_INTERVAL_SEC = intPreferencesKey("autosave_interval_sec")
        val DEFAULT_MODEL_ID = stringPreferencesKey("default_model_id")
        val DEFAULT_STREAMING = booleanPreferencesKey("default_streaming")
        val CONTEXT_RESERVE_RATIO = floatPreferencesKey("context_reserve_ratio")
        val SHOW_SPLASH = booleanPreferencesKey("show_splash")
        val COMPACT_CARDS = booleanPreferencesKey("compact_cards")
        val SELECTED_WORLD_SESSION_ID = stringPreferencesKey("selected_world_session_id")
    }

    val state: Flow<AppPreferencesState> = context.chronicleDataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.RU.code
        val lang = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.RU
        AppPreferencesState(
            language = lang,
            autosaveEnabled = prefs[Keys.AUTOSAVE_ENABLED] ?: true,
            autosaveIntervalSeconds = prefs[Keys.AUTOSAVE_INTERVAL_SEC] ?: 5,
            defaultModelId = prefs[Keys.DEFAULT_MODEL_ID] ?: "gemini-2.5-flash",
            defaultStreamingEnabled = prefs[Keys.DEFAULT_STREAMING] ?: true,
            defaultContextReserveRatio = prefs[Keys.CONTEXT_RESERVE_RATIO] ?: 0.2f,
            showSplashScreen = prefs[Keys.SHOW_SPLASH] ?: true,
            compactArchiveCards = prefs[Keys.COMPACT_CARDS] ?: false,
            selectedWorldSessionId = prefs[Keys.SELECTED_WORLD_SESSION_ID]
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.chronicleDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setAutosaveEnabled(enabled: Boolean) {
        context.chronicleDataStore.edit { it[Keys.AUTOSAVE_ENABLED] = enabled }
    }

    suspend fun setAutosaveIntervalSeconds(seconds: Int) {
        context.chronicleDataStore.edit { it[Keys.AUTOSAVE_INTERVAL_SEC] = seconds.coerceIn(2, 60) }
    }

    suspend fun setDefaultModelId(modelId: String) {
        context.chronicleDataStore.edit { it[Keys.DEFAULT_MODEL_ID] = modelId }
    }

    suspend fun setDefaultStreaming(enabled: Boolean) {
        context.chronicleDataStore.edit { it[Keys.DEFAULT_STREAMING] = enabled }
    }

    suspend fun setShowSplash(show: Boolean) {
        context.chronicleDataStore.edit { it[Keys.SHOW_SPLASH] = show }
    }

    suspend fun setCompactCards(compact: Boolean) {
        context.chronicleDataStore.edit { it[Keys.COMPACT_CARDS] = compact }
    }

    suspend fun setSelectedWorldSessionId(sessionId: String?) {
        context.chronicleDataStore.edit {
            if (sessionId == null) it.remove(Keys.SELECTED_WORLD_SESSION_ID)
            else it[Keys.SELECTED_WORLD_SESSION_ID] = sessionId
        }
    }
}
