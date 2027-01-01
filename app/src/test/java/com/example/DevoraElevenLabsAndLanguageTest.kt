package com.example

import com.example.data.ai.DevoraSecurityUtils
import com.example.data.preferences.ChatLanguage
import com.example.data.preferences.DevoraSettings
import com.example.data.preferences.ElevenLabsModelOption
import com.example.data.preferences.VoiceLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DevoraElevenLabsAndLanguageTest {

    @Test
    fun isAllowedElevenLabsUrl_enforcesHttpsAndOfficialHostOnly() {
        assertTrue(DevoraSecurityUtils.isAllowedElevenLabsUrl("https://api.elevenlabs.io/v1/voices"))
        assertTrue(DevoraSecurityUtils.isAllowedElevenLabsUrl("https://api.elevenlabs.io/v1/text-to-speech/abc12345"))
        assertFalse(DevoraSecurityUtils.isAllowedElevenLabsUrl("http://api.elevenlabs.io/v1/voices"))
        assertFalse(DevoraSecurityUtils.isAllowedElevenLabsUrl("https://evil.example.com/v1/voices"))
        assertFalse(DevoraSecurityUtils.isAllowedElevenLabsUrl("https://user:pass@api.elevenlabs.io/v1/voices"))
    }

    @Test
    fun validateVoiceId_acceptsValidAndRejectsInjection() {
        assertEquals("JBFqnCBsd6RMkjVDRZzb", DevoraSecurityUtils.validateVoiceId("JBFqnCBsd6RMkjVDRZzb"))
        assertEquals("voice_id-123", DevoraSecurityUtils.validateVoiceId("  voice_id-123 "))
        assertNull(DevoraSecurityUtils.validateVoiceId(""))
        assertNull(DevoraSecurityUtils.validateVoiceId("short"))
        assertNull(DevoraSecurityUtils.validateVoiceId("../voices"))
        assertNull(DevoraSecurityUtils.validateVoiceId("id?key=123"))
        assertNull(DevoraSecurityUtils.validateVoiceId("a".repeat(65)))
    }

    @Test
    fun redactSecrets_redactsElevenLabsKeyAndHeader() {
        val sample = "Auth failed: xi-api-key: sk_testexampletoken1234567890"
        val redacted = DevoraSecurityUtils.redactSecrets(sample)
        assertFalse(redacted.contains("sk_testexampletoken1234567890"))
        assertTrue(redacted.contains("[REDACTED]"))
    }

    @Test
    fun cleanTextForSpeech_stripsMarkdownAndCapsLength() {
        val input = "**Hello** *Devora*! ```kotlin val x = 1 ``` # Heading"
        val cleaned = DevoraSecurityUtils.cleanTextForSpeech(input)
        assertFalse(cleaned.contains("**"))
        assertFalse(cleaned.contains("```"))
        assertTrue(cleaned.contains("code snippet"))
        assertTrue(cleaned.contains("Hello Devora!"))

        val huge = "a".repeat(DevoraSecurityUtils.MAX_TTS_CHARS + 500)
        assertEquals(DevoraSecurityUtils.MAX_TTS_CHARS, DevoraSecurityUtils.cleanTextForSpeech(huge).length)
    }

    @Test
    fun chatAndVoiceLanguages_haveIndependentDefaultsAndMappings() {
        val defaults = DevoraSettings()
        assertEquals(ChatLanguage.HINGLISH, defaults.chatLanguage)
        assertEquals(VoiceLanguage.HINDI, defaults.voiceLanguage)

        assertEquals(ChatLanguage.HINGLISH, ChatLanguage.fromCode("AUTO"))
        assertEquals(ChatLanguage.HINGLISH, ChatLanguage.fromCode(null))
        assertEquals(ChatLanguage.HINDI, ChatLanguage.fromCode("HINDI"))
        assertEquals(ChatLanguage.ENGLISH, ChatLanguage.fromCode("ENGLISH"))

        assertEquals("hi", VoiceLanguage.HINDI.isoCode)
        assertEquals("hi-IN", VoiceLanguage.HINDI.speechLocaleTag)
        assertEquals("en", VoiceLanguage.ENGLISH.isoCode)
        assertEquals("en-US", VoiceLanguage.ENGLISH.speechLocaleTag)
    }

    @Test
    fun elevenLabsModelOptions_matchOfficialModels() {
        assertEquals("eleven_flash_v2_5", ElevenLabsModelOption.FLASH_V2_5.modelId)
        assertTrue(ElevenLabsModelOption.FLASH_V2_5.supportsExplicitLanguageCode)
        assertEquals("eleven_multilingual_v2", ElevenLabsModelOption.MULTILINGUAL_V2.modelId)
        assertFalse(ElevenLabsModelOption.MULTILINGUAL_V2.supportsExplicitLanguageCode)
    }

    @Test
    fun extractExplicitMemory_blocksElevenLabsKeys() {
        assertNull(
            DevoraSecurityUtils.extractExplicitMemory("Remember that my token is sk_abcdefghijklmnop1234")
        )
    }
}
