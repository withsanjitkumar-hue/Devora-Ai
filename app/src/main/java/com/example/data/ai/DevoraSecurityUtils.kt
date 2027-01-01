package com.example.data.ai

import java.net.URI

/**
 * Pure-Kotlin security, validation, and conservative memory helpers shared across the app
 * and covered directly by JVM unit tests.
 */
object DevoraSecurityUtils {

    const val MAX_PROMPT_CHARS = 32_000
    const val MAX_MODEL_ID_CHARS = 80
    const val MAX_VOICE_ID_CHARS = 64
    const val MAX_MEMORY_CHARS = 240
    const val MAX_TTS_CHARS = 4_500
    const val GEMINI_API_HOST = "generativelanguage.googleapis.com"
    const val ELEVENLABS_API_HOST = "api.elevenlabs.io"

    private val API_KEY_PATTERN = Regex("AIza[0-9A-Za-z_-]{20,}")
    private val ELEVENLABS_KEY_PATTERN = Regex("\\bsk_[0-9A-Za-z]{16,}")
    private val QUERY_KEY_PATTERN = Regex("([?&]key=)[^&\\s\"']+", RegexOption.IGNORE_CASE)
    private val HEADER_KEY_PATTERN = Regex(
        "((?:x-goog-api-key|xi-api-key)\\s*[:=]\\s*)[^\\s,;\"']+",
        RegexOption.IGNORE_CASE
    )
    private val MODEL_ID_PATTERN = Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{1,79}$")
    private val VOICE_ID_PATTERN = Regex("^[a-zA-Z0-9_-]{8,64}$")

    fun redactSecrets(input: String): String =
        input
            .replace(API_KEY_PATTERN, "[REDACTED]")
            .replace(ELEVENLABS_KEY_PATTERN, "[REDACTED]")
            .replace(QUERY_KEY_PATTERN, "$1[REDACTED]")
            .replace(HEADER_KEY_PATTERN, "$1[REDACTED]")

    /**
     * Strictly validates a Gemini model ID without silently replacing invalid input.
     * Returns the cleaned ID (without leading `models/`), or null if invalid.
     */
    fun validateModelId(raw: String): String? {
        val cleaned = raw.trim().removePrefix("models/")
        if (cleaned.isEmpty() || cleaned.length > MAX_MODEL_ID_CHARS) return null
        if (!MODEL_ID_PATTERN.matches(cleaned)) return null
        if (cleaned.contains("..")) return null
        return cleaned
    }

    /**
     * Strictly validates an ElevenLabs voice ID.
     */
    fun validateVoiceId(raw: String): String? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || cleaned.length > MAX_VOICE_ID_CHARS) return null
        return if (VOICE_ID_PATTERN.matches(cleaned)) cleaned else null
    }

    /**
     * Verifies an outbound endpoint is HTTPS and targets Google's official Gemini API host only.
     */
    fun isAllowedGeminiUrl(url: String): Boolean = isAllowedHttpsHost(url, GEMINI_API_HOST)

    /**
     * Verifies an outbound endpoint is HTTPS and targets ElevenLabs' official API host only.
     */
    fun isAllowedElevenLabsUrl(url: String): Boolean = isAllowedHttpsHost(url, ELEVENLABS_API_HOST)

    private fun isAllowedHttpsHost(url: String, expectedHost: String): Boolean {
        return try {
            val uri = URI(url)
            uri.scheme.equals("https", ignoreCase = true) &&
                uri.host.equals(expectedHost, ignoreCase = true) &&
                uri.userInfo == null
        } catch (_: Exception) {
            false
        }
    }

    fun isPromptWithinLimit(prompt: String): Boolean =
        prompt.length <= MAX_PROMPT_CHARS

    /**
     * Cleans markdown syntax so spoken TTS sounds natural without reading raw symbols.
     */
    fun cleanTextForSpeech(raw: String): String =
        raw
            .replace(Regex("```[\\s\\S]*?```"), " code snippet ")
            .replace(Regex("[#*_`>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_TTS_CHARS)

    data class ExtractedMemory(val content: String, val category: String)

    private val NAME_PATTERNS = listOf(
        Regex("\\bmy name is\\s+([A-Za-z\\u0900-\\u097F][A-Za-z\\u0900-\\u097F\\s.'-]{1,40})", RegexOption.IGNORE_CASE),
        Regex("\\bcall me\\s+([A-Za-z\\u0900-\\u097F][A-Za-z\\u0900-\\u097F\\s.'-]{1,32})", RegexOption.IGNORE_CASE),
        Regex("\\bmera naam\\s+([A-Za-z\\u0900-\\u097F][A-Za-z\\u0900-\\u097F\\s.'-]{1,40})\\s+hai\\b", RegexOption.IGNORE_CASE)
    )

    private val EXPLICIT_MEMORY_PATTERNS = listOf(
        Regex("\\bremember that\\s+([^\\n.!?]{4,180})", RegexOption.IGNORE_CASE) to "Fact",
        Regex("\\byaad rakhna(?:\\s+ki)?\\s+([^\\n.!?]{4,180})", RegexOption.IGNORE_CASE) to "Fact",
        Regex("\\bi prefer\\s+([^\\n.!?]{4,160})", RegexOption.IGNORE_CASE) to "Preference",
        Regex("\\bplease always\\s+([^\\n.!?]{4,160})", RegexOption.IGNORE_CASE) to "Preference"
    )

    private val SENSITIVE_MEMORY_TERMS = Regex(
        "\\b(api[\\s_-]?key|password|passcode|secret|token|otp|cvv|pin\\s*number|credit\\s*card|bank\\s*account)\\b",
        RegexOption.IGNORE_CASE
    )

    private val QUESTION_START_PATTERN = Regex(
        "^(what|who|where|when|why|how|which|is|are|can|could|do|does|did|kya)\\b",
        RegexOption.IGNORE_CASE
    )

    /**
     * Extracts ONLY literal, explicit user self-statements or memory requests.
     * Never invents facts or saves questions or secrets (like API keys, passwords, or tokens).
     */
    fun extractExplicitMemory(userPrompt: String): ExtractedMemory? {
        val text = userPrompt.trim()
        if (text.isEmpty() || text.contains("AIza") || text.contains("sk_") || SENSITIVE_MEMORY_TERMS.containsMatchIn(text)) {
            return null
        }

        for (pattern in NAME_PATTERNS) {
            val match = pattern.find(text) ?: continue
            val name = match.groupValues[1]
                .replace(Regex("\\s+(and|but|please|from|in|who|hai|hoon)\\b.*$", RegexOption.IGNORE_CASE), "")
                .trim()
                .trimEnd(',', '.', '!', '?')
            if (name.length in 2..40) {
                return ExtractedMemory(
                    content = "User's preferred name: $name".take(MAX_MEMORY_CHARS),
                    category = "Identity"
                )
            }
        }

        for ((pattern, category) in EXPLICIT_MEMORY_PATTERNS) {
            val match = pattern.find(text) ?: continue
            val afterMatch = text.getOrNull(match.range.last + 1)
            if (afterMatch == '?') continue
            val captured = match.groupValues[1].trim().trimEnd(',', '.', '!', '?')
            if (captured.length >= 4 && !captured.contains("?") && !QUESTION_START_PATTERN.containsMatchIn(captured)) {
                val prefix = if (category == "Preference") "User prefers: " else ""
                return ExtractedMemory(
                    content = "$prefix$captured".take(MAX_MEMORY_CHARS),
                    category = category
                )
            }
        }
        return null
    }
}
