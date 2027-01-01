package com.example

import com.example.data.ai.DevoraSecurityUtils
import com.example.data.preferences.AiModelOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DevoraSecurityAndLogicTest {

    @Test
    fun redactSecrets_stripsApiKeysQueryParamsAndHeaders() {
        val sample = "Error calling https://generativelanguage.googleapis.com/v1beta/models?key=secret_token_123 " +
            "with x-goog-api-key: AIzaSyDummyExampleKeyForUnitTesting12345"
        val redacted = DevoraSecurityUtils.redactSecrets(sample)

        assertFalse(redacted.contains("secret_token_123"))
        assertFalse(redacted.contains("AIzaSyDummyExampleKeyForUnitTesting12345"))
        assertTrue(redacted.contains("[REDACTED]"))
    }

    @Test
    fun validateModelId_acceptsValidAndRejectsInvalidOrTraversal() {
        assertEquals("gemini-3.5-flash-lite", DevoraSecurityUtils.validateModelId("gemini-3.5-flash-lite"))
        assertEquals("gemini-3.8-flash", DevoraSecurityUtils.validateModelId("models/gemini-3.8-flash"))
        assertEquals("gemini-4-hydrogen", DevoraSecurityUtils.validateModelId("  gemini-4-hydrogen  "))

        assertNull(DevoraSecurityUtils.validateModelId(""))
        assertNull(DevoraSecurityUtils.validateModelId("   "))
        assertNull(DevoraSecurityUtils.validateModelId("../admin"))
        assertNull(DevoraSecurityUtils.validateModelId("gemini flash"))
        assertNull(DevoraSecurityUtils.validateModelId("gemini-3.5?key=abc"))
        assertNull(DevoraSecurityUtils.validateModelId("a".repeat(81)))
    }

    @Test
    fun isAllowedGeminiUrl_enforcesHttpsAndOfficialHostOnly() {
        assertTrue(
            DevoraSecurityUtils.isAllowedGeminiUrl(
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:streamGenerateContent?alt=sse"
            )
        )
        assertFalse(
            DevoraSecurityUtils.isAllowedGeminiUrl(
                "http://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"
            )
        )
        assertFalse(
            DevoraSecurityUtils.isAllowedGeminiUrl(
                "https://evil.example.com/v1beta/models/gemini-3.5-flash-lite:generateContent"
            )
        )
        assertFalse(
            DevoraSecurityUtils.isAllowedGeminiUrl(
                "https://user:pass@generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"
            )
        )
    }

    @Test
    fun isPromptWithinLimit_enforcesMaxCharacters() {
        assertTrue(DevoraSecurityUtils.isPromptWithinLimit("Hello Devora"))
        assertTrue(DevoraSecurityUtils.isPromptWithinLimit("x".repeat(DevoraSecurityUtils.MAX_PROMPT_CHARS)))
        assertFalse(DevoraSecurityUtils.isPromptWithinLimit("x".repeat(DevoraSecurityUtils.MAX_PROMPT_CHARS + 1)))
    }

    @Test
    fun extractExplicitMemory_handlesExplicitFactsAndIgnoresSecretsOrOrdinaryQuestions() {
        val enName = DevoraSecurityUtils.extractExplicitMemory("My name is Rahul and I study CS")
        assertNotNull(enName)
        assertEquals("Identity", enName?.category)
        assertEquals("User's preferred name: Rahul", enName?.content)

        val hiName = DevoraSecurityUtils.extractExplicitMemory("Mera naam Priya hai")
        assertNotNull(hiName)
        assertEquals("User's preferred name: Priya", hiName?.content)

        val fact = DevoraSecurityUtils.extractExplicitMemory("Remember that my exam is on Friday.")
        assertNotNull(fact)
        assertEquals("Fact", fact?.category)
        assertEquals("my exam is on Friday", fact?.content)

        val hiFact = DevoraSecurityUtils.extractExplicitMemory("Yaad rakhna ki mujhe short answers pasand hain.")
        assertNotNull(hiFact)
        assertEquals("mujhe short answers pasand hain", hiFact?.content)

        val pref = DevoraSecurityUtils.extractExplicitMemory("I prefer concise Kotlin examples.")
        assertNotNull(pref)
        assertEquals("Preference", pref?.category)
        assertEquals("User prefers: concise Kotlin examples", pref?.content)

        // Must NOT invent memories from ordinary questions or store API keys
        assertNull(DevoraSecurityUtils.extractExplicitMemory("What is the weather in Delhi?"))
        assertNull(DevoraSecurityUtils.extractExplicitMemory("Remember that my api key is AIzaSyFakeKey123456789012345"))
        assertNull(DevoraSecurityUtils.extractExplicitMemory("Remember that what is my password?"))
    }

    @Test
    fun aiModelOption_containsOnlyCurrentNonDeprecatedModelsAndSafeFallback() {
        val ids = AiModelOption.entries.map { it.modelId }
        assertFalse(ids.contains("gemini-2.0-flash"))
        assertFalse(ids.contains("gemini-2.5-flash"))
        assertTrue(ids.contains("gemini-3.5-flash-lite"))
        assertEquals(AiModelOption.GEMINI_35_FLASH_LITE, AiModelOption.fromId("gemini-2.0-flash"))
        assertEquals(AiModelOption.GEMINI_35_FLASH_LITE, AiModelOption.fromId(null))
    }
}
