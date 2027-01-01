package com.example.data.ai

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.data.preferences.ElevenLabsModelOption
import com.example.data.preferences.VoiceLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "ElevenLabsRepository"
private const val ELEVENLABS_BASE = "https://api.elevenlabs.io/v1"
private const val TTS_CACHE_DIR = "tts_audio"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

data class ElevenLabsVoice(
    val voiceId: String,
    val name: String,
    val category: String = "",
    val accent: String = "",
    val description: String = ""
)

sealed interface ElevenLabsStatus {
    data object Ready : ElevenLabsStatus
    data object Testing : ElevenLabsStatus
    data class Connected(val voiceCount: Int, val latencyMs: Long) : ElevenLabsStatus
    data class Error(val message: String) : ElevenLabsStatus
}

class ElevenLabsApiException(
    val statusCode: Int,
    override val message: String
) : IOException(message)

/**
 * Direct HTTPS client for the official ElevenLabs API.
 * Only sends the text needed for speech synthesis — never chat history, memories, or Gemini keys.
 */
class ElevenLabsRepository(private val context: Context) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .callTimeout(50, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private fun requireApiKey(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) {
            throw IllegalStateException(
                "ElevenLabs API Key is not saved yet. Enter your personal key in Settings -> ElevenLabs API Settings."
            )
        }
        return cleaned
    }

    private fun requireAllowedUrl(url: String): String {
        if (!DevoraSecurityUtils.isAllowedElevenLabsUrl(url)) {
            throw IOException("Blocked non-HTTPS or unauthorized ElevenLabs endpoint.")
        }
        return url
    }

    private fun logDebugOnly(message: String) {
        if (BuildConfig.DEBUG) {
            Log.w(TAG, DevoraSecurityUtils.redactSecrets(message))
        }
    }

    private suspend fun executeCancellable(request: Request): Response =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    if (cont.isActive) cont.resume(response) else response.close()
                }
            })
        }

    private fun parseError(statusCode: Int, rawBody: String): ElevenLabsApiException {
        val parsed = try {
            val root = JSONObject(rawBody)
            when (val detail = root.opt("detail")) {
                is JSONObject -> detail.optString("message").ifBlank { detail.optString("status") }
                is String -> detail
                else -> root.optString("message")
            }
        } catch (_: Exception) {
            ""
        }
        val clean = DevoraSecurityUtils.redactSecrets(parsed.ifBlank { rawBody.take(180) })
        val friendly = when (statusCode) {
            401, 403 -> "Invalid or unauthorized ElevenLabs API key ($statusCode). Check your key permissions in ElevenLabs."
            402 -> "ElevenLabs plan/quota limit reached (402). Check your character quota or subscription."
            404 -> "Selected ElevenLabs voice or endpoint was not found (404). Reload voices and pick an available voice."
            429 -> "ElevenLabs rate limit or character quota exceeded (429). Please wait or check your account usage."
            in 500..599 -> "ElevenLabs service is temporarily unavailable ($statusCode). Using fallback or try again."
            else -> clean.ifBlank { "ElevenLabs API returned HTTP $statusCode." }
        }
        return ElevenLabsApiException(statusCode, friendly)
    }

    suspend fun fetchVoices(apiKeyRaw: String): List<ElevenLabsVoice> = withContext(Dispatchers.IO) {
        val apiKey = requireApiKey(apiKeyRaw)
        val url = requireAllowedUrl("$ELEVENLABS_BASE/voices")
        val request = Request.Builder()
            .url(url)
            .header("xi-api-key", apiKey)
            .header("Accept", "application/json")
            .get()
            .build()

        val response = executeCancellable(request)
        response.use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw parseError(res.code, raw)
            }
            val root = JSONObject(raw)
            val arr = root.optJSONArray("voices") ?: return@withContext emptyList()
            val list = ArrayList<ElevenLabsVoice>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("voice_id").trim()
                val name = obj.optString("name").trim()
                if (DevoraSecurityUtils.validateVoiceId(id) == null || name.isBlank()) continue
                val labels = obj.optJSONObject("labels")
                val accent = labels?.optString("accent").orEmpty()
                val category = obj.optString("category").orEmpty()
                val description = labels?.optString("description").orEmpty()
                    .ifBlank { obj.optString("description").orEmpty() }
                    .take(80)
                list.add(
                    ElevenLabsVoice(
                        voiceId = id,
                        name = name,
                        category = category,
                        accent = accent,
                        description = description
                    )
                )
            }
            list.sortedBy { it.name.lowercase() }
        }
    }

    suspend fun testConnection(apiKeyRaw: String): Pair<ElevenLabsStatus, List<ElevenLabsVoice>> =
        withContext(Dispatchers.IO) {
            val started = System.currentTimeMillis()
            try {
                val voices = fetchVoices(apiKeyRaw)
                val latency = System.currentTimeMillis() - started
                ElevenLabsStatus.Connected(voices.size, latency) to voices
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logDebugOnly("ElevenLabs connection test failed: ${e::class.simpleName}")
                ElevenLabsStatus.Error(formatError(e)) to emptyList()
            }
        }

    /**
     * Synthesizes speech via official POST /v1/text-to-speech/{voice_id} and writes audio to
     * private app cacheDir so MediaPlayer can support Play/Pause/Resume/Stop.
     */
    suspend fun synthesizeToCacheFile(
        apiKeyRaw: String,
        voiceIdRaw: String,
        text: String,
        voiceLanguage: VoiceLanguage,
        model: ElevenLabsModelOption
    ): File = withContext(Dispatchers.IO) {
        val apiKey = requireApiKey(apiKeyRaw)
        val voiceId = DevoraSecurityUtils.validateVoiceId(voiceIdRaw)
            ?: throw IllegalArgumentException("Please select a valid ElevenLabs voice first.")
        val speechText = DevoraSecurityUtils.cleanTextForSpeech(text)
        if (speechText.isBlank()) {
            throw IllegalArgumentException("No readable text available for speech output.")
        }

        val url = requireAllowedUrl("$ELEVENLABS_BASE/text-to-speech/$voiceId")
        val bodyJson = JSONObject().apply {
            put("text", speechText)
            put("model_id", model.modelId)
            if (model.supportsExplicitLanguageCode) {
                put("language_code", voiceLanguage.isoCode)
            }
        }.toString()

        val request = Request.Builder()
            .url(url)
            .header("xi-api-key", apiKey)
            .header("Content-Type", "application/json")
            .header("Accept", "audio/mpeg")
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val response = executeCancellable(request)
        response.use { res ->
            if (!res.isSuccessful) {
                val errBody = res.body?.string().orEmpty()
                throw parseError(res.code, errBody)
            }
            val bytes = res.body?.bytes()
                ?: throw ElevenLabsApiException(502, "ElevenLabs returned an empty audio stream.")
            if (bytes.isEmpty()) {
                throw ElevenLabsApiException(502, "ElevenLabs returned empty audio data.")
            }

            val dir = File(context.cacheDir, TTS_CACHE_DIR).apply { mkdirs() }
            // Keep cache tidy by removing older temporary MP3 clips.
            dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 10 * 60 * 1000L }
                ?.forEach { it.delete() }

            val outFile = File(dir, "tts_${UUID.randomUUID()}.mp3")
            FileOutputStream(outFile).use { it.write(bytes) }
            outFile
        }
    }

    fun clearCachedAudio() {
        try {
            val dir = File(context.cacheDir, TTS_CACHE_DIR)
            if (dir.exists()) dir.deleteRecursively()
        } catch (_: Exception) {
            // Best effort
        }
    }

    fun formatError(e: Throwable): String {
        val raw = DevoraSecurityUtils.redactSecrets(e.message.orEmpty())
        return when (e) {
            is ElevenLabsApiException -> e.message
            is IllegalStateException, is IllegalArgumentException -> raw.ifBlank { "Check ElevenLabs settings." }
            is SocketTimeoutException -> "Connection timed out contacting ElevenLabs. Check your network speed."
            is UnknownHostException -> "No internet connection or DNS error reaching ElevenLabs."
            is ConnectException -> "Unable to connect to ElevenLabs over HTTPS."
            is IOException -> "ElevenLabs network error: ${raw.take(120)}"
            else -> raw.ifBlank { "ElevenLabs voice request failed." }
        }
    }
}
