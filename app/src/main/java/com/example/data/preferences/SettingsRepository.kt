package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "devora_settings")

enum class AiModelOption(
    val modelId: String,
    val displayName: String,
    val subtitle: String,
    val supportsVision: Boolean
) {
    GEMINI_25_FLASH(
        modelId = "gemini-2.5-flash",
        displayName = "Gemini 2.5 Flash",
        subtitle = "Flagship speed, coding, reasoning & vision (Default)",
        supportsVision = true
    ),
    GEMINI_25_FLASH_LITE(
        modelId = "gemini-2.5-flash-lite",
        displayName = "Gemini 2.5 Flash-Lite",
        subtitle = "Ultra-fast lightweight responses & lower quota usage",
        supportsVision = true
    ),
    GEMINI_20_FLASH(
        modelId = "gemini-2.0-flash",
        displayName = "Gemini 2.0 Flash",
        subtitle = "Proven fast multimodal Flash model",
        supportsVision = true
    );

    companion object {
        fun fromId(id: String?): AiModelOption =
            entries.firstOrNull { it.modelId == id } ?: GEMINI_25_FLASH
    }
}

enum class LanguagePreference(val code: String, val label: String, val hint: String) {
    AUTO("AUTO", "Bilingual (EN + हिंदी)", "Responds in English or Hindi matching your message"),
    ENGLISH("ENGLISH", "English", "Always responds in clear English"),
    HINDI("HINDI", "हिंदी (Hindi)", "हमेशा हिंदी में उत्तर देता है")
}

data class DevoraSettings(
    val hasCompletedWelcome: Boolean = false,
    val selectedModel: AiModelOption = AiModelOption.GEMINI_25_FLASH,
    val customModelId: String = "",
    val geminiApiKey: String = "",
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val languagePreference: LanguagePreference = LanguagePreference.AUTO,
    val autoSpeakResponses: Boolean = false
) {
    val effectiveModelId: String
        get() = customModelId.trim().ifEmpty { selectedModel.modelId }

    val effectiveModelDisplayName: String
        get() = customModelId.trim().ifEmpty { selectedModel.displayName }

    val hasApiKey: Boolean
        get() = geminiApiKey.trim().isNotEmpty()

    companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "Friendly, modern, creative assistant style for Devora AI (Your Smart AI Companion by Sanjit FXP). " +
                "Excel at coding, writing, translation, studying, and multimodal vision analysis with clear, accurate, well-structured answers."
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val HAS_COMPLETED_WELCOME = booleanPreferencesKey("has_completed_welcome")
        val SELECTED_MODEL_ID = stringPreferencesKey("selected_model_id")
        val CUSTOM_MODEL_ID = stringPreferencesKey("custom_model_id")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val LANGUAGE_PREF = stringPreferencesKey("language_pref")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val LAST_ACTIVE_SESSION_ID = stringPreferencesKey("last_active_session_id")
    }

    val settingsFlow: Flow<DevoraSettings> = context.dataStore.data.map { prefs ->
        DevoraSettings(
            hasCompletedWelcome = prefs[Keys.HAS_COMPLETED_WELCOME] ?: false,
            selectedModel = AiModelOption.fromId(prefs[Keys.SELECTED_MODEL_ID]),
            customModelId = prefs[Keys.CUSTOM_MODEL_ID].orEmpty(),
            geminiApiKey = prefs[Keys.GEMINI_API_KEY]?.trim().orEmpty(),
            systemPrompt = prefs[Keys.SYSTEM_PROMPT] ?: DevoraSettings.DEFAULT_SYSTEM_PROMPT,
            languagePreference = LanguagePreference.entries.firstOrNull {
                it.code == prefs[Keys.LANGUAGE_PREF]
            } ?: LanguagePreference.AUTO,
            autoSpeakResponses = prefs[Keys.AUTO_SPEAK] ?: false
        )
    }

    suspend fun setWelcomeCompleted() {
        context.dataStore.edit { it[Keys.HAS_COMPLETED_WELCOME] = true }
    }

    suspend fun setSelectedModel(model: AiModelOption) {
        context.dataStore.edit {
            it[Keys.SELECTED_MODEL_ID] = model.modelId
            it[Keys.CUSTOM_MODEL_ID] = ""
        }
    }

    suspend fun setCustomModelId(modelId: String) {
        context.dataStore.edit {
            it[Keys.CUSTOM_MODEL_ID] = modelId.trim()
        }
    }

    suspend fun setGeminiApiKey(apiKey: String) {
        context.dataStore.edit {
            val cleaned = apiKey.trim()
            if (cleaned.isEmpty()) {
                it.remove(Keys.GEMINI_API_KEY)
            } else {
                it[Keys.GEMINI_API_KEY] = cleaned
            }
        }
    }

    suspend fun setSystemPrompt(prompt: String) {
        context.dataStore.edit {
            it[Keys.SYSTEM_PROMPT] = prompt.ifBlank { DevoraSettings.DEFAULT_SYSTEM_PROMPT }
        }
    }

    suspend fun resetSystemPrompt() {
        context.dataStore.edit { it[Keys.SYSTEM_PROMPT] = DevoraSettings.DEFAULT_SYSTEM_PROMPT }
    }

    suspend fun setLanguagePreference(pref: LanguagePreference) {
        context.dataStore.edit { it[Keys.LANGUAGE_PREF] = pref.code }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun getLastActiveSessionId(): String? =
        context.dataStore.data.first()[Keys.LAST_ACTIVE_SESSION_ID]

    suspend fun setLastActiveSessionId(sessionId: String?) {
        context.dataStore.edit { prefs ->
            if (sessionId == null) {
                prefs.remove(Keys.LAST_ACTIVE_SESSION_ID)
            } else {
                prefs[Keys.LAST_ACTIVE_SESSION_ID] = sessionId
            }
        }
    }
}
