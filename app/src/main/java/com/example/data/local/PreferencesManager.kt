package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.AppSettings
import com.example.data.model.SweetVoicePersona
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sushma_prefs")

class PreferencesManager(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val SPEECH_SPEED = floatPreferencesKey("speech_speed")
        val SPEECH_VOLUME = floatPreferencesKey("speech_volume")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val SELECTED_VOICE_NAME = stringPreferencesKey("selected_voice_name")
        val SWEET_VOICE_PERSONA = stringPreferencesKey("sweet_voice_persona")
        val USE_CLOUD_AI_VOICE = booleanPreferencesKey("use_cloud_ai_voice")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            speechSpeed = (prefs[Keys.SPEECH_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            speechVolume = (prefs[Keys.SPEECH_VOLUME] ?: 1.0f).coerceIn(0.0f, 1.0f),
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            selectedVoiceName = prefs[Keys.SELECTED_VOICE_NAME] ?: "",
            sweetVoicePersona = SweetVoicePersona.fromVoiceName(prefs[Keys.SWEET_VOICE_PERSONA]),
            useCloudAiVoice = prefs[Keys.USE_CLOUD_AI_VOICE] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setSpeechSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.SPEECH_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setSpeechVolume(volume: Float) {
        context.dataStore.edit { it[Keys.SPEECH_VOLUME] = volume.coerceIn(0.0f, 1.0f) }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MEMORY_ENABLED] = enabled }
    }

    suspend fun setSelectedVoiceName(voiceName: String) {
        context.dataStore.edit { it[Keys.SELECTED_VOICE_NAME] = voiceName }
    }

    suspend fun setSweetVoicePersona(persona: SweetVoicePersona) {
        context.dataStore.edit { it[Keys.SWEET_VOICE_PERSONA] = persona.voiceName }
    }

    suspend fun setUseCloudAiVoice(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_CLOUD_AI_VOICE] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }
}
