package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.ai.ConnectionStatus
import com.example.data.ai.DevoraAiRepository
import com.example.data.ai.DevoraSecurityUtils
import com.example.data.ai.ElevenLabsRepository
import com.example.data.ai.ElevenLabsStatus
import com.example.data.ai.ElevenLabsVoice
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.DevoraDatabase
import com.example.data.local.MemoryItemEntity
import com.example.data.preferences.AiModelOption
import com.example.data.preferences.ChatLanguage
import com.example.data.preferences.DevoraSettings
import com.example.data.preferences.ElevenLabsModelOption
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.VoiceLanguage
import com.example.voice.VoiceManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "DevoraViewModel"

sealed interface ImageStudioState {
    data object Idle : ImageStudioState
    data object Loading : ImageStudioState
    data class VisionStreaming(val text: String) : ImageStudioState
    data class VisionResult(val text: String, val modelUsed: String) : ImageStudioState
    data class GeneratedBitmap(val bitmap: Bitmap, val prompt: String) : ImageStudioState
    data class Error(val message: String) : ImageStudioState
}

data class TrendingPrompt(
    val title: String,
    val subtitle: String,
    val prompt: String,
    val mode: String,
    val badge: String
)

class DevoraViewModel(application: Application) : AndroidViewModel(application) {

    private val db = DevoraDatabase.getInstance(application)
    private val chatDao = db.chatDao()
    private val memoryDao = db.memoryDao()
    private val settingsRepository = SettingsRepository(application)
    private val aiRepository = DevoraAiRepository(application)
    private val elevenLabsRepository = ElevenLabsRepository(application)
    val voiceManager = VoiceManager(application, elevenLabsRepository)

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    val settings: StateFlow<DevoraSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, DevoraSettings())

    val sessions: StateFlow<List<ChatSessionEntity>> = chatDao.observeSessions()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val memories: StateFlow<List<MemoryItemEntity>> = memoryDao.observeMemories()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Always holds a unique conversation UUID. Empty new chats exist only in memory/DataStore
    // until the user sends a message, keeping Chat History clean and preventing old chats from mixing.
    private val _activeSessionId = MutableStateFlow(UUID.randomUUID().toString())
    val activeSessionId: StateFlow<String> = _activeSessionId.asStateFlow()

    private val _activeMode = MutableStateFlow("GENERAL")
    val activeMode: StateFlow<String> = _activeMode.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<ChatMessageEntity>> = _activeSessionId
        .flatMapLatest { id -> chatDao.observeMessages(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _chatInput = MutableStateFlow("")
    val chatInput: StateFlow<String> = _chatInput.asStateFlow()

    private val _pendingImageUri = MutableStateFlow<String?>(null)
    val pendingImageUri: StateFlow<String?> = _pendingImageUri.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _connectionStatus = MutableStateFlow<ConnectionStatus>(ConnectionStatus.Ready)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _elevenLabsStatus = MutableStateFlow<ElevenLabsStatus>(ElevenLabsStatus.Ready)
    val elevenLabsStatus: StateFlow<ElevenLabsStatus> = _elevenLabsStatus.asStateFlow()

    private val _elevenLabsVoices = MutableStateFlow<List<ElevenLabsVoice>>(emptyList())
    val elevenLabsVoices: StateFlow<List<ElevenLabsVoice>> = _elevenLabsVoices.asStateFlow()

    private val _isLoadingVoices = MutableStateFlow(false)
    val isLoadingVoices: StateFlow<Boolean> = _isLoadingVoices.asStateFlow()

    private val _imageStudioState = MutableStateFlow<ImageStudioState>(ImageStudioState.Idle)
    val imageStudioState: StateFlow<ImageStudioState> = _imageStudioState.asStateFlow()

    private val _selectedStudioImageUri = MutableStateFlow<String?>(null)
    val selectedStudioImageUri: StateFlow<String?> = _selectedStudioImageUri.asStateFlow()

    private val _toastEvent = MutableStateFlow<String?>(null)
    val toastEvent: StateFlow<String?> = _toastEvent.asStateFlow()

    private var activeGenerationJob: Job? = null
    private val sendInFlight = AtomicBoolean(false)
    private val testInFlight = AtomicBoolean(false)
    private val elevenLabsInFlight = AtomicBoolean(false)
    private val studioInFlight = AtomicBoolean(false)

    @Volatile
    private var hasExplicitSessionAction = false

    init {
        viewModelScope.launch {
            settingsRepository.migrateLegacyPlaintextKeyIfNeeded()
            _settingsLoaded.value = true

            val savedId = settingsRepository.getLastActiveSessionId()
            if (!hasExplicitSessionAction) {
                if (!savedId.isNullOrBlank()) {
                    // Respect the exact last conversation ID — even if it is a fresh empty New Chat
                    // that has no rows in Room yet. Never silently load an older conversation!
                    val existing = chatDao.getSession(savedId)
                    _activeSessionId.value = savedId
                    _activeMode.value = existing?.mode ?: "GENERAL"
                } else {
                    // Fresh install / no saved session ID: persist our unique empty conversation ID.
                    settingsRepository.setLastActiveSessionId(_activeSessionId.value)
                }
            }
        }
    }

    val trendingPrompts = listOf(
        TrendingPrompt(
            title = "Explain Code Architecture",
            subtitle = "Clean Kotlin, Python, or JS walkthrough",
            prompt = "Explain how clean MVVM architecture works in modern apps with a concise code example.",
            mode = "CODE",
            badge = "Code"
        ),
        TrendingPrompt(
            title = "Hindi <-> English Coach",
            subtitle = "Natural bilingual translation & tone",
            prompt = "Translate 'Future belongs to curious minds who keep learning every day' into natural Hindi and explain two nuances.",
            mode = "TRANSLATE",
            badge = "Hindi/EN"
        ),
        TrendingPrompt(
            title = "Study Deep-Dive",
            subtitle = "Break complex topics into intuition",
            prompt = "Teach me how neural networks learn using backpropagation in simple intuitive steps plus a quick 2-question quiz.",
            mode = "STUDY",
            badge = "Study"
        ),
        TrendingPrompt(
            title = "Polish My Email",
            subtitle = "Executive, warm, concise rewrite",
            prompt = "Help me write a concise, confident project update email to my team summarizing progress and next milestones.",
            mode = "WRITING",
            badge = "Writing"
        )
    )

    private fun logDebugError(contextLabel: String, e: Throwable) {
        if (BuildConfig.DEBUG) {
            Log.w(TAG, "$contextLabel: ${e::class.simpleName}")
        }
    }

    fun completeWelcome() {
        viewModelScope.launch {
            settingsRepository.setWelcomeCompleted()
        }
    }

    fun updateChatInput(value: String) {
        _chatInput.value = value
    }

    fun clearToast() {
        _toastEvent.value = null
    }

    fun clearChatError() {
        _chatError.value = null
    }

    fun attachImageFromPicker(uri: Uri) {
        viewModelScope.launch {
            val savedUri = aiRepository.persistPickedImageToAppStorage(uri)
            if (savedUri != null) {
                _pendingImageUri.value = savedUri
            } else {
                _toastEvent.value = "Could not load selected image (unsupported type or too large)."
            }
        }
    }

    fun clearPendingImage() {
        val old = _pendingImageUri.value
        _pendingImageUri.value = null
        if (!old.isNullOrBlank()) {
            viewModelScope.launch {
                aiRepository.deleteAttachmentFiles(listOf(old))
            }
        }
    }

    /**
     * Generates a fresh unique conversation ID immediately, clears active chat UI state,
     * and leaves all previous conversations untouched in Chat History.
     */
    fun startNewChat(mode: String = "GENERAL", initialPrompt: String? = null) {
        hasExplicitSessionAction = true
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        sendInFlight.set(false)
        voiceManager.stopSpeaking()

        val newConversationId = UUID.randomUUID().toString()
        _isGenerating.value = false
        _streamingText.value = ""
        _chatError.value = null
        _pendingImageUri.value = null
        _chatInput.value = ""
        _activeMode.value = mode
        _activeSessionId.value = newConversationId

        viewModelScope.launch {
            settingsRepository.setLastActiveSessionId(newConversationId)
        }

        if (!initialPrompt.isNullOrBlank()) {
            sendMessage(overridePrompt = initialPrompt, targetSessionId = newConversationId)
        }
    }

    fun openSession(session: ChatSessionEntity) {
        hasExplicitSessionAction = true
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        sendInFlight.set(false)
        voiceManager.stopSpeaking()

        _isGenerating.value = false
        _streamingText.value = ""
        _chatError.value = null
        _pendingImageUri.value = null
        _chatInput.value = ""
        _activeSessionId.value = session.id
        _activeMode.value = session.mode

        viewModelScope.launch {
            settingsRepository.setLastActiveSessionId(session.id)
        }
    }

    fun sendQuickPrompt(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        // Ensure suggested prompts start cleanly in the current active (new) conversation ID.
        sendMessage(overridePrompt = trimmed, targetSessionId = _activeSessionId.value)
    }

    fun sendMessage(overridePrompt: String? = null, targetSessionId: String? = null) {
        val promptText = (overridePrompt ?: _chatInput.value).trim()
        val imageUri = _pendingImageUri.value
        if (promptText.isBlank() && imageUri == null) return
        if (!DevoraSecurityUtils.isPromptWithinLimit(promptText)) {
            _toastEvent.value = "Message is too long (maximum ${DevoraSecurityUtils.MAX_PROMPT_CHARS} characters)."
            return
        }
        if (activeGenerationJob?.isActive == true || !sendInFlight.compareAndSet(false, true)) {
            return
        }

        hasExplicitSessionAction = true
        val sessionId = targetSessionId ?: _activeSessionId.value
        val sessionMode = _activeMode.value
        val effectivePrompt = promptText.ifBlank { "Please analyze this image." }
        _chatInput.value = ""
        _pendingImageUri.value = null
        _chatError.value = null

        activeGenerationJob = viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                // Guarantee the session row exists in Room for this exact conversation ID.
                if (chatDao.getSession(sessionId) == null) {
                    val title = effectivePrompt.take(42).let {
                        if (effectivePrompt.length > 42) "$it..." else it
                    }
                    chatDao.insertSession(
                        ChatSessionEntity(
                            id = sessionId,
                            title = title,
                            mode = sessionMode,
                            preview = effectivePrompt.take(80),
                            messageCount = 0,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                    settingsRepository.setLastActiveSessionId(sessionId)
                }

                val existingHistory = chatDao.getMessagesOnce(sessionId)
                val msgTimestamp = maxOf(now, (existingHistory.lastOrNull()?.timestamp ?: 0L) + 1L)
                val userMsg = ChatMessageEntity(
                    id = UUID.randomUUID().toString(),
                    sessionId = sessionId,
                    role = "user",
                    text = effectivePrompt,
                    imageUri = imageUri,
                    timestamp = msgTimestamp
                )
                chatDao.upsertMessage(userMsg)
                updateSessionSummary(sessionId, effectivePrompt, existingHistory.size + 1)

                maybeAutoSaveExplicitMemory(effectivePrompt)

                streamAssistantReply(
                    sessionId = sessionId,
                    historyBeforeTurn = existingHistory,
                    userPrompt = effectivePrompt,
                    imageUri = imageUri,
                    sessionMode = sessionMode,
                    minAiTimestamp = msgTimestamp + 1L
                )
            } finally {
                sendInFlight.set(false)
            }
        }
    }

    private suspend fun maybeAutoSaveExplicitMemory(userPrompt: String) {
        if (!settings.value.memoryEnabled) return
        val extracted = DevoraSecurityUtils.extractExplicitMemory(userPrompt) ?: return
        val existing = memoryDao.getMemoriesOnce()
        val alreadySaved = existing.any {
            it.content.equals(extracted.content, ignoreCase = true)
        }
        if (!alreadySaved) {
            memoryDao.upsertMemory(
                MemoryItemEntity(
                    id = UUID.randomUUID().toString(),
                    content = extracted.content,
                    category = extracted.category
                )
            )
            _toastEvent.value = "Saved to Devora Memory: ${extracted.content.take(60)}"
        }
    }

    private suspend fun streamAssistantReply(
        sessionId: String,
        historyBeforeTurn: List<ChatMessageEntity>,
        userPrompt: String,
        imageUri: String?,
        sessionMode: String,
        minAiTimestamp: Long = System.currentTimeMillis()
    ) {
        if (_activeSessionId.value == sessionId) {
            _isGenerating.value = true
            _streamingText.value = ""
            _chatError.value = null
        }

        try {
            val currentSettings = settings.value
            val currentMemories = if (currentSettings.memoryEnabled) memories.value else emptyList()
            val result = aiRepository.streamChatTurn(
                historyMessages = historyBeforeTurn,
                userPrompt = userPrompt,
                imageUri = imageUri,
                settings = currentSettings,
                memories = currentMemories,
                mode = sessionMode,
                onChunk = { partial ->
                    if (_activeSessionId.value == sessionId) {
                        _streamingText.value = partial
                    }
                }
            )

            val aiMsg = ChatMessageEntity(
                id = UUID.randomUUID().toString(),
                sessionId = sessionId,
                role = "model",
                text = result.fullText,
                modelUsed = result.modelUsed,
                timestamp = maxOf(System.currentTimeMillis(), minAiTimestamp)
            )
            chatDao.upsertMessage(aiMsg)
            val count = chatDao.getMessagesOnce(sessionId).size
            updateSessionSummary(sessionId, result.fullText, count)
            _connectionStatus.value = ConnectionStatus.Connected(result.modelUsed, 0L)

            if (currentSettings.autoSpeakResponses && _activeSessionId.value == sessionId) {
                voiceManager.speak(aiMsg.id, aiMsg.text, currentSettings)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logDebugError("Chat turn failed", e)
            val friendly = aiRepository.formatAiError(e)
            if (_activeSessionId.value == sessionId) {
                _chatError.value = friendly
            }
            val errorMsg = ChatMessageEntity(
                id = UUID.randomUUID().toString(),
                sessionId = sessionId,
                role = "model",
                text = friendly,
                isError = true,
                timestamp = maxOf(System.currentTimeMillis(), minAiTimestamp)
            )
            chatDao.upsertMessage(errorMsg)
            val count = chatDao.getMessagesOnce(sessionId).size
            updateSessionSummary(sessionId, friendly, count)
        } finally {
            if (_activeSessionId.value == sessionId) {
                _isGenerating.value = false
                _streamingText.value = ""
            }
        }
    }

    fun stopGenerating() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        sendInFlight.set(false)
        val partial = _streamingText.value.trim()
        val sessionId = _activeSessionId.value
        if (partial.isNotBlank()) {
            viewModelScope.launch {
                val stoppedText = "$partial\n\n*(Stopped)*"
                val lastTs = chatDao.getMessagesOnce(sessionId).lastOrNull()?.timestamp ?: 0L
                chatDao.upsertMessage(
                    ChatMessageEntity(
                        id = UUID.randomUUID().toString(),
                        sessionId = sessionId,
                        role = "model",
                        text = stoppedText,
                        modelUsed = settings.value.effectiveModelDisplayName,
                        timestamp = maxOf(System.currentTimeMillis(), lastTs + 1L)
                    )
                )
                val count = chatDao.getMessagesOnce(sessionId).size
                updateSessionSummary(sessionId, stoppedText, count)
            }
        }
        _isGenerating.value = false
        _streamingText.value = ""
    }

    fun regenerateMessage(targetMessage: ChatMessageEntity) {
        if (activeGenerationJob?.isActive == true || !sendInFlight.compareAndSet(false, true)) return
        val sessionId = targetMessage.sessionId
        val sessionMode = _activeMode.value
        activeGenerationJob = viewModelScope.launch {
            try {
                val all = chatDao.getMessagesOnce(sessionId)
                val targetIdx = all.indexOfFirst { it.id == targetMessage.id }
                if (targetIdx <= 0) return@launch

                val precedingUserMsg = all.subList(0, targetIdx).lastOrNull { it.role == "user" } ?: return@launch
                val historyBeforeUser = all.subList(0, all.indexOf(precedingUserMsg))

                chatDao.deleteMessagesFromTimestamp(sessionId, targetMessage.timestamp)
                streamAssistantReply(
                    sessionId = sessionId,
                    historyBeforeTurn = historyBeforeUser,
                    userPrompt = precedingUserMsg.text,
                    imageUri = precedingUserMsg.imageUri,
                    sessionMode = sessionMode
                )
            } finally {
                sendInFlight.set(false)
            }
        }
    }

    fun editAndResendUserMessage(userMessage: ChatMessageEntity, updatedText: String) {
        val trimmed = updatedText.trim()
        if (trimmed.isBlank()) return
        if (!DevoraSecurityUtils.isPromptWithinLimit(trimmed)) {
            _toastEvent.value = "Message is too long (maximum ${DevoraSecurityUtils.MAX_PROMPT_CHARS} characters)."
            return
        }
        if (activeGenerationJob?.isActive == true || !sendInFlight.compareAndSet(false, true)) return
        val sessionId = userMessage.sessionId
        val sessionMode = _activeMode.value

        activeGenerationJob = viewModelScope.launch {
            try {
                val all = chatDao.getMessagesOnce(sessionId)
                val idx = all.indexOfFirst { it.id == userMessage.id }
                if (idx < 0) return@launch

                val historyBefore = all.subList(0, idx)
                chatDao.deleteMessagesFromTimestamp(sessionId, userMessage.timestamp)

                val editedMsg = userMessage.copy(
                    text = trimmed,
                    timestamp = System.currentTimeMillis()
                )
                chatDao.upsertMessage(editedMsg)

                streamAssistantReply(
                    sessionId = sessionId,
                    historyBeforeTurn = historyBefore,
                    userPrompt = trimmed,
                    imageUri = editedMsg.imageUri,
                    sessionMode = sessionMode
                )
            } finally {
                sendInFlight.set(false)
            }
        }
    }

    fun clearActiveConversation() {
        val sessionId = _activeSessionId.value
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        sendInFlight.set(false)
        voiceManager.stopSpeaking()
        _isGenerating.value = false
        _streamingText.value = ""
        _chatError.value = null
        val freshId = UUID.randomUUID().toString()
        _activeSessionId.value = freshId
        viewModelScope.launch {
            val uris = chatDao.getMessagesOnce(sessionId).mapNotNull { it.imageUri }
            chatDao.deleteMessagesForSession(sessionId)
            chatDao.deleteSession(sessionId)
            aiRepository.deleteAttachmentFiles(uris)
            settingsRepository.setLastActiveSessionId(freshId)
            _toastEvent.value = "Conversation cleared"
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            if (_activeSessionId.value == sessionId) {
                activeGenerationJob?.cancel()
                activeGenerationJob = null
                sendInFlight.set(false)
                voiceManager.stopSpeaking()
                _isGenerating.value = false
                _streamingText.value = ""
                val freshId = UUID.randomUUID().toString()
                _activeSessionId.value = freshId
                settingsRepository.setLastActiveSessionId(freshId)
            }
            val uris = chatDao.getMessagesOnce(sessionId).mapNotNull { it.imageUri }
            chatDao.deleteSession(sessionId)
            aiRepository.deleteAttachmentFiles(uris)
            _toastEvent.value = "Conversation deleted"
        }
    }

    fun clearAllChatHistory() {
        hasExplicitSessionAction = true
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        sendInFlight.set(false)
        voiceManager.stopSpeaking()
        _isGenerating.value = false
        _streamingText.value = ""
        _chatError.value = null
        _pendingImageUri.value = null
        _selectedStudioImageUri.value = null
        val freshId = UUID.randomUUID().toString()
        _activeSessionId.value = freshId
        viewModelScope.launch {
            chatDao.clearAllSessions()
            aiRepository.deleteAllAttachmentFiles()
            settingsRepository.setLastActiveSessionId(freshId)
            _toastEvent.value = "All chat history deleted"
        }
    }

    suspend fun buildExportText(sessionId: String): String {
        val session = chatDao.getSession(sessionId)
        val msgs = chatDao.getMessagesOnce(sessionId)
        return buildString {
            appendLine("# ${session?.title ?: "Devora AI Conversation"}")
            appendLine("Exported from Devora AI")
            appendLine()
            msgs.forEach { msg ->
                val sender = if (msg.role == "user") "You" else "Devora AI"
                appendLine("**$sender:**")
                appendLine(msg.text)
                appendLine()
            }
        }
    }

    // --- Memory System ---
    fun setMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setMemoryEnabled(enabled)
            _toastEvent.value = if (enabled) {
                "Personal memory enabled"
            } else {
                "Personal memory paused — saved memories won't be sent to Gemini"
            }
        }
    }

    fun saveMemory(content: String, category: String = "Preference") {
        val trimmed = content.trim()
        if (trimmed.isBlank()) return
        if (trimmed.contains("AIza") || trimmed.contains("sk_")) {
            _toastEvent.value = "For security, API keys cannot be saved in Devora Memory."
            return
        }
        viewModelScope.launch {
            memoryDao.upsertMemory(
                MemoryItemEntity(
                    id = UUID.randomUUID().toString(),
                    content = trimmed.take(DevoraSecurityUtils.MAX_MEMORY_CHARS),
                    category = category
                )
            )
            _toastEvent.value = "Saved to Devora Memory"
        }
    }

    fun updateMemory(existing: MemoryItemEntity, updatedContent: String) {
        val trimmed = updatedContent.trim()
        if (trimmed.isBlank()) return
        if (trimmed.contains("AIza") || trimmed.contains("sk_")) {
            _toastEvent.value = "For security, API keys cannot be saved in Devora Memory."
            return
        }
        viewModelScope.launch {
            memoryDao.upsertMemory(
                existing.copy(content = trimmed.take(DevoraSecurityUtils.MAX_MEMORY_CHARS))
            )
            _toastEvent.value = "Memory updated"
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            memoryDao.deleteMemory(id)
            _toastEvent.value = "Memory deleted"
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryDao.clearAllMemories()
            _toastEvent.value = "All saved memories cleared"
        }
    }

    // --- Gemini Settings & Diagnostics ---
    fun setSelectedModel(model: AiModelOption) {
        viewModelScope.launch {
            settingsRepository.setSelectedModel(model)
            _connectionStatus.value = ConnectionStatus.Ready
            _toastEvent.value = "Active model set to ${model.displayName}"
        }
    }

    fun setCustomModelId(modelId: String) {
        val raw = modelId.trim()
        if (raw.isEmpty()) {
            viewModelScope.launch {
                settingsRepository.setCustomModelId("")
                _connectionStatus.value = ConnectionStatus.Ready
                _toastEvent.value = "Using selected preset model: ${settings.value.selectedModel.displayName}"
            }
            return
        }
        val validated = DevoraSecurityUtils.validateModelId(raw)
        if (validated == null) {
            _toastEvent.value = "Invalid model ID. Use only letters, numbers, '.', '_', or '-' (e.g. gemini-3.5-flash-lite)."
            return
        }
        viewModelScope.launch {
            settingsRepository.setCustomModelId(validated)
            _connectionStatus.value = ConnectionStatus.Ready
            _toastEvent.value = "Custom Gemini model applied: $validated"
        }
    }

    fun setGeminiApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        viewModelScope.launch {
            settingsRepository.setGeminiApiKey(cleaned)
            _connectionStatus.value = ConnectionStatus.Ready
            _toastEvent.value = if (cleaned.isEmpty()) {
                "Gemini API Key deleted from this device"
            } else {
                "Gemini API Key encrypted & saved on this device"
            }
        }
    }

    fun setSystemPrompt(prompt: String) {
        viewModelScope.launch {
            settingsRepository.setSystemPrompt(prompt)
            _toastEvent.value = "System prompt updated"
        }
    }

    fun resetSystemPrompt() {
        viewModelScope.launch {
            settingsRepository.resetSystemPrompt()
            _toastEvent.value = "System prompt reset to default"
        }
    }

    // --- Independent Chat Language & Voice Language ---
    fun setChatLanguage(language: ChatLanguage) {
        viewModelScope.launch {
            settingsRepository.setChatLanguage(language)
            _toastEvent.value = "Chat Language set to ${language.label}"
        }
    }

    fun setVoiceLanguage(language: VoiceLanguage) {
        viewModelScope.launch {
            settingsRepository.setVoiceLanguage(language)
            _toastEvent.value = "Voice Language set to ${language.label}"
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoSpeak(enabled)
        }
    }

    // --- ElevenLabs API Settings ---
    fun setElevenLabsApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        viewModelScope.launch {
            voiceManager.stopSpeaking()
            settingsRepository.setElevenLabsApiKey(cleaned)
            _elevenLabsStatus.value = ElevenLabsStatus.Ready
            if (cleaned.isEmpty()) {
                _elevenLabsVoices.value = emptyList()
                _toastEvent.value = "ElevenLabs API Key deleted from this device"
            } else {
                _toastEvent.value = "ElevenLabs API Key encrypted & saved on this device"
            }
        }
    }

    fun testElevenLabsConnection(draftKey: String? = null) {
        if (!elevenLabsInFlight.compareAndSet(false, true)) return
        val keyToTest = draftKey?.trim()?.takeIf { it.isNotEmpty() } ?: settings.value.elevenLabsApiKey
        viewModelScope.launch {
            try {
                _elevenLabsStatus.value = ElevenLabsStatus.Testing
                val (status, voices) = elevenLabsRepository.testConnection(keyToTest)
                _elevenLabsStatus.value = status
                if (voices.isNotEmpty()) {
                    _elevenLabsVoices.value = voices
                }
            } finally {
                elevenLabsInFlight.set(false)
            }
        }
    }

    fun fetchElevenLabsVoices(draftKey: String? = null) {
        if (!elevenLabsInFlight.compareAndSet(false, true)) return
        val keyToUse = draftKey?.trim()?.takeIf { it.isNotEmpty() } ?: settings.value.elevenLabsApiKey
        viewModelScope.launch {
            _isLoadingVoices.value = true
            try {
                val voices = elevenLabsRepository.fetchVoices(keyToUse)
                _elevenLabsVoices.value = voices
                _elevenLabsStatus.value = ElevenLabsStatus.Connected(voices.size, 0L)
                _toastEvent.value = if (voices.isEmpty()) {
                    "No voices returned for this ElevenLabs account."
                } else {
                    "Loaded ${voices.size} ElevenLabs voices"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logDebugError("Fetch ElevenLabs voices failed", e)
                val msg = elevenLabsRepository.formatError(e)
                _elevenLabsStatus.value = ElevenLabsStatus.Error(msg)
                _toastEvent.value = msg
            } finally {
                _isLoadingVoices.value = false
                elevenLabsInFlight.set(false)
            }
        }
    }

    fun selectElevenLabsVoice(voice: ElevenLabsVoice) {
        viewModelScope.launch {
            settingsRepository.setElevenLabsVoice(voice.voiceId, voice.name)
            _toastEvent.value = "Selected ElevenLabs voice: ${voice.name}"
        }
    }

    fun setElevenLabsModel(model: ElevenLabsModelOption) {
        viewModelScope.launch {
            settingsRepository.setElevenLabsModel(model)
            _toastEvent.value = "ElevenLabs model set to ${model.displayName}"
        }
    }

    fun previewElevenLabsVoice(draftKey: String? = null) {
        val current = settings.value
        val key = draftKey?.trim()?.takeIf { it.isNotEmpty() } ?: current.elevenLabsApiKey
        val voiceId = current.elevenLabsVoiceId
        val voiceName = current.elevenLabsVoiceName.ifBlank { "selected" }
        if (key.isBlank()) {
            _toastEvent.value = "Save or enter your ElevenLabs API key first."
            return
        }
        if (voiceId.isBlank()) {
            _toastEvent.value = "Load voices and select an ElevenLabs voice to preview."
            return
        }
        voiceManager.previewElevenLabsVoice(key, voiceId, voiceName, current)
    }

    fun speakMessage(messageId: String, text: String) {
        voiceManager.speak(messageId, text, settings.value)
    }

    fun pauseOrResumeVoice() {
        voiceManager.pauseOrResumePlayback()
    }

    fun stopVoicePlayback() {
        voiceManager.stopSpeaking()
    }

    fun testAiConnection(draftKey: String? = null) {
        if (!testInFlight.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val cleanedDraft = draftKey?.trim()
                val overrideKey = cleanedDraft?.takeIf { it.isNotEmpty() }
                _connectionStatus.value = ConnectionStatus.Testing
                _connectionStatus.value = aiRepository.testConnection(settings.value, overrideKey)
            } finally {
                testInFlight.set(false)
            }
        }
    }

    // --- Voice Input (respects VoiceLanguage independently of ChatLanguage) ---
    fun toggleVoiceInput(autoSend: Boolean = false) {
        if (voiceManager.isListening.value) {
            voiceManager.stopListening()
            return
        }
        voiceManager.startListening(settings.value.voiceLanguage) { recognized ->
            if (autoSend) {
                sendMessage(overridePrompt = recognized)
            } else {
                val existing = _chatInput.value.trim()
                _chatInput.value = if (existing.isEmpty()) recognized else "$existing $recognized"
            }
        }
    }

    // --- Image AI Studio ---
    fun selectStudioImage(uri: Uri) {
        viewModelScope.launch {
            val saved = aiRepository.persistPickedImageToAppStorage(uri)
            if (saved != null) {
                _selectedStudioImageUri.value = saved
                _imageStudioState.value = ImageStudioState.Idle
            } else {
                _imageStudioState.value = ImageStudioState.Error("Failed to read selected image (unsupported type or too large).")
            }
        }
    }

    fun analyzeStudioImage(prompt: String) {
        val uriStr = _selectedStudioImageUri.value ?: run {
            _imageStudioState.value = ImageStudioState.Error("Please select an image first.")
            return
        }
        if (!studioInFlight.compareAndSet(false, true)) return
        viewModelScope.launch {
            _imageStudioState.value = ImageStudioState.Loading
            try {
                val bitmap = aiRepository.loadScaledBitmapFromUriString(uriStr)
                    ?: throw IllegalStateException("Unable to decode image.")
                val currentSettings = settings.value
                val currentMemories = if (currentSettings.memoryEnabled) memories.value else emptyList()
                val res = aiRepository.streamVisionAnalysis(
                    bitmap = bitmap,
                    prompt = prompt,
                    settings = currentSettings,
                    memories = currentMemories,
                    onChunk = { partial ->
                        _imageStudioState.value = ImageStudioState.VisionStreaming(partial)
                    }
                )
                _imageStudioState.value = ImageStudioState.VisionResult(res.fullText, res.modelUsed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logDebugError("Vision analysis failed", e)
                _imageStudioState.value = ImageStudioState.Error(aiRepository.formatAiError(e))
            } finally {
                studioInFlight.set(false)
            }
        }
    }

    fun generateStudioImage(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        if (!studioInFlight.compareAndSet(false, true)) return
        viewModelScope.launch {
            _imageStudioState.value = ImageStudioState.Loading
            try {
                val bmp = aiRepository.generateImageDirectly(trimmed, settings.value)
                _imageStudioState.value = ImageStudioState.GeneratedBitmap(bmp, trimmed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logDebugError("Image generation failed", e)
                _imageStudioState.value = ImageStudioState.Error(aiRepository.formatAiError(e))
            } finally {
                studioInFlight.set(false)
            }
        }
    }

    fun clearStudioState() {
        _imageStudioState.value = ImageStudioState.Idle
    }

    private suspend fun updateSessionSummary(sessionId: String, previewText: String, count: Int) {
        chatDao.updateSessionSummary(
            sessionId = sessionId,
            preview = previewText.replace("\n", " ").take(90),
            messageCount = count,
            updatedAt = System.currentTimeMillis()
        )
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }
}
