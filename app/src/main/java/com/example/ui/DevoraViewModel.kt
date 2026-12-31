package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ConnectionStatus
import com.example.data.ai.DevoraAiRepository
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.DevoraDatabase
import com.example.data.local.MemoryItemEntity
import com.example.data.preferences.AiModelOption
import com.example.data.preferences.DevoraSettings
import com.example.data.preferences.LanguagePreference
import com.example.data.preferences.SettingsRepository
import com.example.voice.VoiceManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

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
    val voiceManager = VoiceManager(application)

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    val settings: StateFlow<DevoraSettings> = settingsRepository.settingsFlow
        .onEach { _settingsLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, DevoraSettings())

    val sessions: StateFlow<List<ChatSessionEntity>> = chatDao.observeSessions()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val memories: StateFlow<List<MemoryItemEntity>> = memoryDao.observeMemories()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _activeMode = MutableStateFlow("GENERAL")
    val activeMode: StateFlow<String> = _activeMode.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<ChatMessageEntity>> = _activeSessionId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else chatDao.observeMessages(id)
        }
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

    private val _imageStudioState = MutableStateFlow<ImageStudioState>(ImageStudioState.Idle)
    val imageStudioState: StateFlow<ImageStudioState> = _imageStudioState.asStateFlow()

    private val _selectedStudioImageUri = MutableStateFlow<String?>(null)
    val selectedStudioImageUri: StateFlow<String?> = _selectedStudioImageUri.asStateFlow()

    private val _toastEvent = MutableStateFlow<String?>(null)
    val toastEvent: StateFlow<String?> = _toastEvent.asStateFlow()

    private var activeGenerationJob: Job? = null

    @Volatile
    private var hasExplicitSessionAction = false

    init {
        viewModelScope.launch {
            val savedId = settingsRepository.getLastActiveSessionId()
            val restored = if (!savedId.isNullOrBlank()) {
                chatDao.getSession(savedId)
            } else {
                null
            } ?: chatDao.getLatestSession()
            if (!hasExplicitSessionAction && restored != null && _activeSessionId.value == null) {
                _activeSessionId.value = restored.id
                _activeMode.value = restored.mode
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
                _toastEvent.value = "Could not load selected image."
            }
        }
    }

    fun clearPendingImage() {
        _pendingImageUri.value = null
    }

    fun startNewChat(mode: String = "GENERAL", initialPrompt: String? = null) {
        hasExplicitSessionAction = true
        activeGenerationJob?.cancel()
        _isGenerating.value = false
        _streamingText.value = ""
        _chatError.value = null
        _pendingImageUri.value = null
        _activeSessionId.value = null
        _activeMode.value = mode
        viewModelScope.launch {
            settingsRepository.setLastActiveSessionId(null)
        }
        if (!initialPrompt.isNullOrBlank()) {
            _chatInput.value = initialPrompt
            sendMessage()
        } else {
            _chatInput.value = ""
        }
    }

    fun openSession(session: ChatSessionEntity) {
        hasExplicitSessionAction = true
        activeGenerationJob?.cancel()
        _isGenerating.value = false
        _streamingText.value = ""
        _chatError.value = null
        _pendingImageUri.value = null
        _activeSessionId.value = session.id
        _activeMode.value = session.mode
        viewModelScope.launch {
            settingsRepository.setLastActiveSessionId(session.id)
        }
    }

    fun sendMessage(overridePrompt: String? = null) {
        if (_isGenerating.value) return
        val promptText = (overridePrompt ?: _chatInput.value).trim()
        val imageUri = _pendingImageUri.value
        if (promptText.isBlank() && imageUri == null) return
        hasExplicitSessionAction = true

        val effectivePrompt = promptText.ifBlank { "Please analyze this image." }
        _chatInput.value = ""
        _pendingImageUri.value = null
        _chatError.value = null

        activeGenerationJob = viewModelScope.launch {
            val now = System.currentTimeMillis()
            val sessionId = _activeSessionId.value ?: UUID.randomUUID().toString().also { newId ->
                val title = effectivePrompt.take(42).let {
                    if (effectivePrompt.length > 42) "$it..." else it
                }
                chatDao.insertSession(
                    ChatSessionEntity(
                        id = newId,
                        title = title,
                        mode = _activeMode.value,
                        preview = effectivePrompt.take(80),
                        messageCount = 0,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                _activeSessionId.value = newId
                settingsRepository.setLastActiveSessionId(newId)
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

            streamAssistantReply(
                sessionId = sessionId,
                historyBeforeTurn = existingHistory,
                userPrompt = effectivePrompt,
                imageUri = imageUri,
                minAiTimestamp = msgTimestamp + 1L
            )
        }
    }

    private suspend fun streamAssistantReply(
        sessionId: String,
        historyBeforeTurn: List<ChatMessageEntity>,
        userPrompt: String,
        imageUri: String?,
        minAiTimestamp: Long = System.currentTimeMillis()
    ) {
        _isGenerating.value = true
        _streamingText.value = ""
        _chatError.value = null

        try {
            val currentSettings = settings.value
            val currentMemories = memories.value
            val result = aiRepository.streamChatTurn(
                historyMessages = historyBeforeTurn,
                userPrompt = userPrompt,
                imageUri = imageUri,
                settings = currentSettings,
                memories = currentMemories,
                mode = _activeMode.value,
                onChunk = { partial ->
                    _streamingText.value = partial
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

            if (currentSettings.autoSpeakResponses) {
                voiceManager.speak(aiMsg.id, aiMsg.text)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat turn failed", e)
            val friendly = aiRepository.formatAiError(e)
            _chatError.value = friendly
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
            _isGenerating.value = false
            _streamingText.value = ""
        }
    }

    fun stopGenerating() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        val partial = _streamingText.value.trim()
        val sessionId = _activeSessionId.value
        if (partial.isNotBlank() && sessionId != null) {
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
        if (_isGenerating.value) return
        val sessionId = _activeSessionId.value ?: return
        activeGenerationJob = viewModelScope.launch {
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
                imageUri = precedingUserMsg.imageUri
            )
        }
    }

    fun editAndResendUserMessage(userMessage: ChatMessageEntity, updatedText: String) {
        val trimmed = updatedText.trim()
        if (trimmed.isBlank() || _isGenerating.value) return
        val sessionId = _activeSessionId.value ?: return

        activeGenerationJob = viewModelScope.launch {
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
                imageUri = editedMsg.imageUri
            )
        }
    }

    fun clearActiveConversation() {
        val sessionId = _activeSessionId.value ?: return
        activeGenerationJob?.cancel()
        _isGenerating.value = false
        _streamingText.value = ""
        _chatError.value = null
        viewModelScope.launch {
            chatDao.deleteMessagesForSession(sessionId)
            chatDao.deleteSession(sessionId)
            _activeSessionId.value = null
            settingsRepository.setLastActiveSessionId(null)
            _toastEvent.value = "Conversation cleared"
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            if (_activeSessionId.value == sessionId) {
                activeGenerationJob?.cancel()
                _activeSessionId.value = null
                settingsRepository.setLastActiveSessionId(null)
            }
            chatDao.deleteSession(sessionId)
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
    fun saveMemory(content: String, category: String = "Preference") {
        val trimmed = content.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            memoryDao.upsertMemory(
                MemoryItemEntity(
                    id = UUID.randomUUID().toString(),
                    content = trimmed.take(240),
                    category = category
                )
            )
            _toastEvent.value = "Saved to Devora Memory"
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            memoryDao.deleteMemory(id)
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryDao.clearAllMemories()
            _toastEvent.value = "All saved memories cleared"
        }
    }

    // --- Settings & Diagnostics ---
    fun setSelectedModel(model: AiModelOption) {
        viewModelScope.launch {
            settingsRepository.setSelectedModel(model)
            _connectionStatus.value = ConnectionStatus.Ready
        }
    }

    fun setCustomModelId(modelId: String) {
        viewModelScope.launch {
            val trimmed = modelId.trim()
            settingsRepository.setCustomModelId(trimmed)
            _connectionStatus.value = ConnectionStatus.Ready
            _toastEvent.value = if (trimmed.isEmpty()) {
                "Using selected preset Gemini model"
            } else {
                "Custom Gemini model set to $trimmed"
            }
        }
    }

    fun setGeminiApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        viewModelScope.launch {
            settingsRepository.setGeminiApiKey(cleaned)
            _connectionStatus.value = ConnectionStatus.Ready
            _toastEvent.value = if (cleaned.isEmpty()) {
                "Gemini API Key cleared"
            } else {
                "Gemini API Key saved locally"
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

    fun setLanguagePreference(pref: LanguagePreference) {
        viewModelScope.launch {
            settingsRepository.setLanguagePreference(pref)
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutoSpeak(enabled)
        }
    }

    fun testAiConnection(draftKey: String? = null) {
        viewModelScope.launch {
            val cleanedDraft = draftKey?.trim()
            if (!cleanedDraft.isNullOrEmpty() && cleanedDraft != settings.value.geminiApiKey) {
                settingsRepository.setGeminiApiKey(cleanedDraft)
            }
            _connectionStatus.value = ConnectionStatus.Testing
            _connectionStatus.value = aiRepository.testConnection(settings.value, cleanedDraft)
        }
    }

    // --- Voice Input ---
    fun toggleVoiceInput(autoSend: Boolean = false) {
        if (voiceManager.isListening.value) {
            voiceManager.stopListening()
            return
        }
        voiceManager.startListening(settings.value.languagePreference) { recognized ->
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
                _imageStudioState.value = ImageStudioState.Error("Failed to read selected image.")
            }
        }
    }

    fun analyzeStudioImage(prompt: String) {
        val uriStr = _selectedStudioImageUri.value ?: run {
            _imageStudioState.value = ImageStudioState.Error("Please select an image first.")
            return
        }
        viewModelScope.launch {
            _imageStudioState.value = ImageStudioState.Loading
            try {
                val bitmap = aiRepository.loadScaledBitmapFromUriString(uriStr)
                    ?: throw IllegalStateException("Unable to decode image.")
                val res = aiRepository.streamVisionAnalysis(
                    bitmap = bitmap,
                    prompt = prompt,
                    settings = settings.value,
                    memories = memories.value,
                    onChunk = { partial ->
                        _imageStudioState.value = ImageStudioState.VisionStreaming(partial)
                    }
                )
                _imageStudioState.value = ImageStudioState.VisionResult(res.fullText, res.modelUsed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision analysis failed", e)
                _imageStudioState.value = ImageStudioState.Error(aiRepository.formatAiError(e))
            }
        }
    }

    fun generateStudioImage(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _imageStudioState.value = ImageStudioState.Loading
            try {
                val bmp = aiRepository.generateImageDirectly(trimmed, settings.value)
                _imageStudioState.value = ImageStudioState.GeneratedBitmap(bmp, trimmed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageStudioState.value = ImageStudioState.Error(aiRepository.formatAiError(e))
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
