package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.security.SecureKeyStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "devora_settings")

enum class AiModelOption(
    val modelId: String,
    val displayName: String,
    val subtitle: String,
    val supportsVision: Boolean
) {
    GEMINI_35_FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Flash-Lite",
        subtitle = "Default fast model with 1M context & low quota usage",
        supportsVision = true
    ),
    GEMINI_38_FLASH(
        modelId = "gemini-3.8-flash",
        displayName = "Gemini 3.8 Flash",
        subtitle = "Strong reasoning, coding & multimodal analysis",
        supportsVision = true
    ),
    GEMINI_4_HYDROGEN(
        modelId = "gemini-4-hydrogen",
        displayName = "Gemini 4 Hydrogen",
        subtitle = "Fast Gemini 4 model for coding & everyday tasks",
        supportsVision = true
    );

    companion object {
        fun fromId(id: String?): AiModelOption =
            entries.firstOrNull { it.modelId == id } ?: GEMINI_35_FLASH_LITE
    }
}

/**
 * Controls the language style Devora AI writes its chat responses in.
 * Independent from [VoiceLanguage].
 */
enum class ChatLanguage(val code: String, val label: String, val hint: String) {
    HINGLISH(
        code = "HINGLISH",
        label = "Hinglish",
        hint = "Natural Hindi-English mix (Roman Hinglish or Devanagari when appropriate)"
    ),
    HINDI(
        code = "HINDI",
        label = "हिंदी (Hindi)",
        hint = "Responds clearly in Hindi (Devanagari script)"
    ),
    ENGLISH(
        code = "ENGLISH",
        label = "English",
        hint = "Always responds in clear, natural English"
    );

    companion object {
        fun fromCode(code: String?): ChatLanguage = when (code) {
            "HINDI" -> HINDI
            "ENGLISH" -> ENGLISH
            "HINGLISH" -> HINGLISH
            "AUTO" -> HINGLISH
            else -> HINGLISH
        }
    }
}

/**
 * Controls speech recognition and voice output language independently of [ChatLanguage].
 */
enum class VoiceLanguage(
    val code: String,
    val label: String,
    val isoCode: String,
    val speechLocaleTag: String,
    val hint: String
) {
    HINDI(
        code = "HINDI",
        label = "Hindi (हिन्दी)",
        isoCode = "hi",
        speechLocaleTag = "hi-IN",
        hint = "Uses Hindi voice input & output where supported"
    ),
    ENGLISH(
        code = "ENGLISH",
        label = "English",
        isoCode = "en",
        speechLocaleTag = "en-US",
        hint = "Uses English voice input & output where supported"
    );

    companion object {
        fun fromCode(code: String?): VoiceLanguage = when (code) {
            "ENGLISH" -> ENGLISH
            "HINDI" -> HINDI
            else -> HINDI
        }
    }
}

enum class ElevenLabsModelOption(
    val modelId: String,
    val displayName: String,
    val subtitle: String,
    val supportsExplicitLanguageCode: Boolean
) {
    FLASH_V2_5(
        modelId = "eleven_flash_v2_5",
        displayName = "Eleven Flash v2.5",
        subtitle = "Fast multilingual TTS; sends explicit Hindi/English language_code",
        supportsExplicitLanguageCode = true
    ),
    MULTILINGUAL_V2(
        modelId = "eleven_multilingual_v2",
        displayName = "Eleven Multilingual v2",
        subtitle = "Rich expressive multilingual voice synthesis (auto-detects text)",
        supportsExplicitLanguageCode = false
    );

    companion object {
        fun fromId(id: String?): ElevenLabsModelOption =
            entries.firstOrNull { it.modelId == id } ?: FLASH_V2_5
    }
}

data class DevoraSettings(
    val hasCompletedWelcome: Boolean = false,
    val selectedModel: AiModelOption = AiModelOption.GEMINI_35_FLASH_LITE,
    val customModelId: String = "",
    val geminiApiKey: String = "",
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val chatLanguage: ChatLanguage = ChatLanguage.HINGLISH,
    val voiceLanguage: VoiceLanguage = VoiceLanguage.HINDI,
    val autoSpeakResponses: Boolean = false,
    val memoryEnabled: Boolean = true,
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "",
    val elevenLabsVoiceName: String = "",
    val elevenLabsModel: ElevenLabsModelOption = ElevenLabsModelOption.FLASH_V2_5
) {
    val effectiveModelId: String
        get() = customModelId.trim().ifEmpty { selectedModel.modelId }

    val effectiveModelDisplayName: String
        get() = customModelId.trim().ifEmpty { selectedModel.displayName }

    val hasApiKey: Boolean
        get() = geminiApiKey.trim().isNotEmpty()

    val hasElevenLabsKey: Boolean
        get() = elevenLabsApiKey.trim().isNotEmpty()

    val isElevenLabsReady: Boolean
        get() = hasElevenLabsKey && elevenLabsVoiceId.trim().isNotEmpty()

    companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "Friendly, modern, creative assistant style for Devora AI (Your Smart AI Companion by Sanjit FXP). " +
                "Excel at coding, writing, translation, studying, and multimodal vision analysis with clear, accurate, well-structured answers."
    }
}

class SettingsRepository(private val context: Context) {

    private val secureKeyStorage = SecureKeyStorage(context)
    private val geminiApiKeyFlow = MutableStateFlow("")
    private val elevenLabsApiKeyFlow = MutableStateFlow("")

    private object Keys {
        val HAS_COMPLETED_WELCOME = booleanPreferencesKey("has_completed_welcome")
        val SELECTED_MODEL_ID = stringPreferencesKey("selected_model_id")
        val CUSTOM_MODEL_ID = stringPreferencesKey("custom_model_id")
        val LEGACY_GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val LEGACY_LANGUAGE_PREF = stringPreferencesKey("language_pref")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val CHAT_LANGUAGE = stringPreferencesKey("chat_language")
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val LAST_ACTIVE_SESSION_ID = stringPreferencesKey("last_active_session_id")
        val ELEVENLABS_VOICE_ID = stringPreferencesKey("elevenlabs_voice_id")
        val ELEVENLABS_VOICE_NAME = stringPreferencesKey("elevenlabs_voice_name")
        val ELEVENLABS_MODEL_ID = stringPreferencesKey("elevenlabs_model_id")
    }

    init {
        geminiApiKeyFlow.value = secureKeyStorage.readApiKey()
        elevenLabsApiKeyFlow.value = secureKeyStorage.readElevenLabsApiKey()
    }

    /**
     * Migrates any pre-upgrade plaintext Gemini API key stored in DataStore into Android Keystore
     * AES-256-GCM storage and deletes the plaintext preference immediately.
     */
    suspend fun migrateLegacyPlaintextKeyIfNeeded() = withContext(Dispatchers.IO) {
        val prefs = context.dataStore.data.first()
        val legacyKey = prefs[Keys.LEGACY_GEMINI_API_KEY]?.trim().orEmpty()
        if (legacyKey.isNotEmpty()) {
            if (secureKeyStorage.readApiKey().isEmpty()) {
                secureKeyStorage.saveApiKey(legacyKey)
            }
            context.dataStore.edit { it.remove(Keys.LEGACY_GEMINI_API_KEY) }
        } else if (prefs.contains(Keys.LEGACY_GEMINI_API_KEY)) {
            context.dataStore.edit { it.remove(Keys.LEGACY_GEMINI_API_KEY) }
        }
        geminiApiKeyFlow.value = secureKeyStorage.readApiKey()
        elevenLabsApiKeyFlow.value = secureKeyStorage.readElevenLabsApiKey()
    }

    val settingsFlow: Flow<DevoraSettings> = combine(
        context.dataStore.data,
        geminiApiKeyFlow,
        elevenLabsApiKeyFlow
    ) { prefs, geminiKey, elevenLabsKey ->
        val resolvedChatLang = prefs[Keys.CHAT_LANGUAGE]
            ?.let(ChatLanguage::fromCode)
            ?: prefs[Keys.LEGACY_LANGUAGE_PREF]?.let(ChatLanguage::fromCode)
            ?: ChatLanguage.HINGLISH

        val resolvedVoiceLang = prefs[Keys.VOICE_LANGUAGE]
            ?.let(VoiceLanguage::fromCode)
            ?: VoiceLanguage.HINDI

        DevoraSettings(
            hasCompletedWelcome = prefs[Keys.HAS_COMPLETED_WELCOME] ?: false,
            selectedModel = AiModelOption.fromId(prefs[Keys.SELECTED_MODEL_ID]),
            customModelId = prefs[Keys.CUSTOM_MODEL_ID].orEmpty(),
            geminiApiKey = geminiKey,
            systemPrompt = prefs[Keys.SYSTEM_PROMPT] ?: DevoraSettings.DEFAULT_SYSTEM_PROMPT,
            chatLanguage = resolvedChatLang,
            voiceLanguage = resolvedVoiceLang,
            autoSpeakResponses = prefs[Keys.AUTO_SPEAK] ?: false,
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            elevenLabsApiKey = elevenLabsKey,
            elevenLabsVoiceId = prefs[Keys.ELEVENLABS_VOICE_ID].orEmpty(),
            elevenLabsVoiceName = prefs[Keys.ELEVENLABS_VOICE_NAME].orEmpty(),
            elevenLabsModel = ElevenLabsModelOption.fromId(prefs[Keys.ELEVENLABS_MODEL_ID])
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

    suspend fun setGeminiApiKey(apiKey: String) = withContext(Dispatchers.IO) {
        val cleaned = apiKey.trim()
        if (cleaned.isEmpty()) {
            secureKeyStorage.clearApiKey()
        } else {
            secureKeyStorage.saveApiKey(cleaned)
        }
        context.dataStore.edit { it.remove(Keys.LEGACY_GEMINI_API_KEY) }
        geminiApiKeyFlow.value = cleaned
    }

    suspend fun setElevenLabsApiKey(apiKey: String) = withContext(Dispatchers.IO) {
        val cleaned = apiKey.trim()
        if (cleaned.isEmpty()) {
            secureKeyStorage.clearElevenLabsApiKey()
            context.dataStore.edit {
                it.remove(Keys.ELEVENLABS_VOICE_ID)
                it.remove(Keys.ELEVENLABS_VOICE_NAME)
            }
        } else {
            secureKeyStorage.saveElevenLabsApiKey(cleaned)
        }
        elevenLabsApiKeyFlow.value = cleaned
    }

    suspend fun setElevenLabsVoice(voiceId: String, voiceName: String) {
        context.dataStore.edit {
            it[Keys.ELEVENLABS_VOICE_ID] = voiceId.trim()
            it[Keys.ELEVENLABS_VOICE_NAME] = voiceName.trim()
        }
    }

    suspend fun setElevenLabsModel(model: ElevenLabsModelOption) {
        context.dataStore.edit {
            it[Keys.ELEVENLABS_MODEL_ID] = model.modelId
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

    suspend fun setChatLanguage(language: ChatLanguage) {
        context.dataStore.edit { it[Keys.CHAT_LANGUAGE] = language.code }
    }

    suspend fun setVoiceLanguage(language: VoiceLanguage) {
        context.dataStore.edit { it[Keys.VOICE_LANGUAGE] = language.code }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MEMORY_ENABLED] = enabled }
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
