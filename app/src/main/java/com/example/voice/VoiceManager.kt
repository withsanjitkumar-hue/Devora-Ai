package com.example.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.BuildConfig
import com.example.data.ai.DevoraSecurityUtils
import com.example.data.ai.ElevenLabsRepository
import com.example.data.preferences.DevoraSettings
import com.example.data.preferences.VoiceLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private const val TAG = "VoiceManager"

enum class VoiceEngine(val displayLabel: String) {
    NONE("No active playback"),
    ELEVENLABS("ElevenLabs TTS"),
    ANDROID_TTS("Android Built-in TTS")
}

enum class VoicePlaybackState {
    IDLE,
    LOADING,
    PLAYING,
    PAUSED
}

class VoiceManager(
    private val context: Context,
    private val elevenLabsRepository: ElevenLabsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var mediaPlayer: MediaPlayer? = null
    private var currentAudioFile: File? = null
    private var synthesisJob: Job? = null
    private var ttsReady = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _voiceNotice = MutableStateFlow<String?>(null)
    val voiceNotice: StateFlow<String?> = _voiceNotice.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    private val _playbackState = MutableStateFlow(VoicePlaybackState.IDLE)
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    private val _activeVoiceEngine = MutableStateFlow(VoiceEngine.NONE)
    val activeVoiceEngine: StateFlow<VoiceEngine> = _activeVoiceEngine.asStateFlow()

    private val _isPreviewingVoice = MutableStateFlow(false)
    val isPreviewingVoice: StateFlow<Boolean> = _isPreviewingVoice.asStateFlow()

    // Track last Android TTS text so Stop/Replay or Pause fallback feels responsive.
    private var lastAndroidTtsMessageId: String? = null
    private var lastAndroidTtsText: String? = null
    private var lastAndroidTtsLanguage: VoiceLanguage = VoiceLanguage.HINDI

    init {
        initTts()
    }

    private fun initTts() {
        try {
            textToSpeech = TextToSpeech(context.applicationContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _speakingMessageId.value = utteranceId
                            _activeVoiceEngine.value = VoiceEngine.ANDROID_TTS
                            _playbackState.value = VoicePlaybackState.PLAYING
                        }

                        override fun onDone(utteranceId: String?) {
                            if (_speakingMessageId.value == utteranceId && _activeVoiceEngine.value == VoiceEngine.ANDROID_TTS) {
                                _speakingMessageId.value = null
                                _playbackState.value = VoicePlaybackState.IDLE
                                _activeVoiceEngine.value = VoiceEngine.NONE
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (_speakingMessageId.value == utteranceId && _activeVoiceEngine.value == VoiceEngine.ANDROID_TTS) {
                                _speakingMessageId.value = null
                                _playbackState.value = VoicePlaybackState.IDLE
                                _activeVoiceEngine.value = VoiceEngine.NONE
                                _voiceError.value = "Android TTS playback failed for this message."
                            }
                        }
                    })
                }
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Failed to initialize TTS: ${e::class.simpleName}")
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(
        voiceLanguage: VoiceLanguage,
        onFinalResult: (String) -> Unit
    ) {
        _voiceError.value = null
        if (!isSpeechRecognitionAvailable()) {
            _voiceError.value = "Speech recognition service is not available on this device."
            return
        }

        // Stop active voice playback before capturing microphone input.
        stopSpeaking()

        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _partialText.value = ""
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _partialText.value = ""
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network error during voice recognition."
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Please try speaking again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        else -> "Voice input stopped (code $error)."
                    }
                    if (error != SpeechRecognizer.ERROR_CLIENT) {
                        _voiceError.value = msg
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull().orEmpty().trim()
                    _partialText.value = ""
                    if (best.isNotEmpty()) {
                        onFinalResult(best)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _partialText.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLanguage.speechLocaleTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, voiceLanguage.speechLocaleTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Error starting speech recognizer: ${e::class.simpleName}")
            _isListening.value = false
            _voiceError.value = "Unable to start voice recognition."
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "stopListening error: ${e::class.simpleName}")
        } finally {
            _isListening.value = false
        }
    }

    fun clearVoiceError() {
        _voiceError.value = null
        _voiceNotice.value = null
    }

    /**
     * Speaks a message using ElevenLabs when configured (key + voice selected).
     * Transparently falls back to Android built-in TTS when ElevenLabs is not configured or fails,
     * and clearly updates [activeVoiceEngine] and [voiceNotice] so the user always knows which engine spoke.
     */
    fun speak(messageId: String, text: String, settings: DevoraSettings) {
        _voiceError.value = null
        _voiceNotice.value = null

        // If tapping Play on the currently paused ElevenLabs message, resume directly.
        if (_speakingMessageId.value == messageId && _playbackState.value == VoicePlaybackState.PAUSED) {
            resumePlayback()
            return
        }

        // If tapping the currently playing or loading message, stop it.
        if (_speakingMessageId.value == messageId &&
            (_playbackState.value == VoicePlaybackState.PLAYING || _playbackState.value == VoicePlaybackState.LOADING)
        ) {
            stopSpeaking()
            return
        }

        val cleanText = DevoraSecurityUtils.cleanTextForSpeech(text)
        if (cleanText.isBlank()) return

        // Always prevent overlapping audio.
        stopSpeaking()

        if (settings.isElevenLabsReady) {
            speakWithElevenLabs(
                messageId = messageId,
                text = cleanText,
                apiKey = settings.elevenLabsApiKey,
                voiceId = settings.elevenLabsVoiceId,
                voiceLanguage = settings.voiceLanguage,
                settings = settings,
                allowFallback = true,
                isPreview = false
            )
        } else {
            if (settings.hasElevenLabsKey && settings.elevenLabsVoiceId.isBlank()) {
                _voiceNotice.value = "No ElevenLabs voice selected — using Android Built-in TTS."
            }
            speakWithAndroidTts(messageId, cleanText, settings.voiceLanguage)
        }
    }

    fun previewElevenLabsVoice(
        apiKey: String,
        voiceId: String,
        voiceName: String,
        settings: DevoraSettings
    ) {
        _voiceError.value = null
        _voiceNotice.value = null

        if (_isPreviewingVoice.value) {
            stopSpeaking()
            return
        }

        stopSpeaking()

        val sampleText = when (settings.voiceLanguage) {
            VoiceLanguage.HINDI -> "नमस्ते! मैं देवोरा एआई हूँ। यह $voiceName आवाज़ का प्रीव्यू है।"
            VoiceLanguage.ENGLISH -> "Hello! I am Devora AI. This is a preview of the $voiceName voice."
        }

        _isPreviewingVoice.value = true
        speakWithElevenLabs(
            messageId = "voice_preview",
            text = sampleText,
            apiKey = apiKey,
            voiceId = voiceId,
            voiceLanguage = settings.voiceLanguage,
            settings = settings,
            allowFallback = false,
            isPreview = true
        )
    }

    private fun speakWithElevenLabs(
        messageId: String,
        text: String,
        apiKey: String,
        voiceId: String,
        voiceLanguage: VoiceLanguage,
        settings: DevoraSettings,
        allowFallback: Boolean,
        isPreview: Boolean
    ) {
        _speakingMessageId.value = messageId
        _activeVoiceEngine.value = VoiceEngine.ELEVENLABS
        _playbackState.value = VoicePlaybackState.LOADING

        synthesisJob = scope.launch {
            try {
                val mp3File = elevenLabsRepository.synthesizeToCacheFile(
                    apiKeyRaw = apiKey,
                    voiceIdRaw = voiceId,
                    text = text,
                    voiceLanguage = voiceLanguage,
                    model = settings.elevenLabsModel
                )
                playAudioFile(messageId, mp3File, isPreview)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = elevenLabsRepository.formatError(e)
                if (BuildConfig.DEBUG) Log.w(TAG, "ElevenLabs TTS failed: ${e::class.simpleName}")
                _isPreviewingVoice.value = false
                if (allowFallback && ttsReady) {
                    _voiceNotice.value = "ElevenLabs unavailable ($errMsg) — switched to Android Built-in TTS fallback."
                    speakWithAndroidTts(messageId, text, voiceLanguage)
                } else {
                    _speakingMessageId.value = null
                    _activeVoiceEngine.value = VoiceEngine.NONE
                    _playbackState.value = VoicePlaybackState.IDLE
                    _voiceError.value = errMsg
                }
            }
        }
    }

    private fun playAudioFile(messageId: String, audioFile: File, isPreview: Boolean) {
        releaseMediaPlayerOnly()
        currentAudioFile = audioFile
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(audioFile.absolutePath)
                setOnPreparedListener { mp ->
                    _speakingMessageId.value = messageId
                    _activeVoiceEngine.value = VoiceEngine.ELEVENLABS
                    _playbackState.value = VoicePlaybackState.PLAYING
                    mp.start()
                }
                setOnCompletionListener {
                    stopSpeaking()
                }
                setOnErrorListener { _, _, _ ->
                    _voiceError.value = "Audio playback failed."
                    stopSpeaking()
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
            _isPreviewingVoice.value = isPreview
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "MediaPlayer start failed: ${e::class.simpleName}")
            _voiceError.value = "Unable to play generated audio."
            stopSpeaking()
        }
    }

    private fun speakWithAndroidTts(
        messageId: String,
        cleanText: String,
        voiceLanguage: VoiceLanguage
    ) {
        if (!ttsReady) {
            _voiceError.value = "Android built-in Text-to-Speech engine is not ready yet."
            _speakingMessageId.value = null
            _activeVoiceEngine.value = VoiceEngine.NONE
            _playbackState.value = VoicePlaybackState.IDLE
            return
        }

        lastAndroidTtsMessageId = messageId
        lastAndroidTtsText = cleanText
        lastAndroidTtsLanguage = voiceLanguage

        val targetLocale = when (voiceLanguage) {
            VoiceLanguage.HINDI -> Locale.forLanguageTag("hi-IN")
            VoiceLanguage.ENGLISH -> Locale.US
        }
        val langResult = textToSpeech?.setLanguage(targetLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            _voiceNotice.value = "Selected ${voiceLanguage.label} voice pack isn't installed on this device; using system default voice."
        }

        _speakingMessageId.value = messageId
        _activeVoiceEngine.value = VoiceEngine.ANDROID_TTS
        _playbackState.value = VoicePlaybackState.PLAYING
        textToSpeech?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, messageId)
    }

    fun pauseOrResumePlayback() {
        when (_activeVoiceEngine.value) {
            VoiceEngine.ELEVENLABS -> {
                val player = mediaPlayer ?: return
                try {
                    if (_playbackState.value == VoicePlaybackState.PLAYING && player.isPlaying) {
                        player.pause()
                        _playbackState.value = VoicePlaybackState.PAUSED
                    } else if (_playbackState.value == VoicePlaybackState.PAUSED) {
                        player.start()
                        _playbackState.value = VoicePlaybackState.PLAYING
                    }
                } catch (e: Exception) {
                    if (BuildConfig.DEBUG) Log.w(TAG, "Pause/resume error: ${e::class.simpleName}")
                }
            }
            VoiceEngine.ANDROID_TTS -> {
                if (_playbackState.value == VoicePlaybackState.PLAYING) {
                    // Android TextToSpeech does not natively expose mid-utterance pause; stop cleanly & allow replay.
                    try {
                        textToSpeech?.stop()
                    } catch (_: Exception) {
                    }
                    _playbackState.value = VoicePlaybackState.PAUSED
                } else if (_playbackState.value == VoicePlaybackState.PAUSED) {
                    val id = lastAndroidTtsMessageId
                    val txt = lastAndroidTtsText
                    if (!id.isNullOrBlank() && !txt.isNullOrBlank()) {
                        speakWithAndroidTts(id, txt, lastAndroidTtsLanguage)
                    } else {
                        stopSpeaking()
                    }
                }
            }
            VoiceEngine.NONE -> Unit
        }
    }

    private fun resumePlayback() {
        if (_playbackState.value == VoicePlaybackState.PAUSED) {
            pauseOrResumePlayback()
        }
    }

    fun stopSpeaking() {
        synthesisJob?.cancel()
        synthesisJob = null
        releaseMediaPlayerOnly()
        try {
            textToSpeech?.stop()
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "TTS stop error: ${e::class.simpleName}")
        } finally {
            _speakingMessageId.value = null
            _playbackState.value = VoicePlaybackState.IDLE
            _activeVoiceEngine.value = VoiceEngine.NONE
            _isPreviewingVoice.value = false
        }
    }

    private fun releaseMediaPlayerOnly() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        try {
            currentAudioFile?.delete()
        } catch (_: Exception) {
        }
        currentAudioFile = null
    }

    fun release() {
        try {
            stopSpeaking()
            speechRecognizer?.destroy()
            speechRecognizer = null
            textToSpeech?.stop()
            textToSpeech?.shutdown()
            textToSpeech = null
            elevenLabsRepository.clearCachedAudio()
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Release error: ${e::class.simpleName}")
        } finally {
            scope.cancel()
        }
    }
}
