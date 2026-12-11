package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object StudioHttpClient {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}

class VeoVideoAdapter : VideoProviderAdapter {
    override val id: String = "veo"
    override val providerName: String = "Google Veo"

    override fun getStatus(configuredEndpoint: String): ProviderStatusCard {
        val hasEndpoint = configuredEndpoint.isNotBlank()
        return ProviderStatusCard(
            id = id,
            name = providerName,
            capability = "Text-to-Video & Image-to-Video + Audio",
            status = if (hasEndpoint) ProviderConnectionStatus.CONNECTED else ProviderConnectionStatus.BACKEND_REQUIRED,
            detail = if (hasEndpoint) {
                "Connected to custom server endpoint: $configuredEndpoint"
            } else {
                "Google Veo requires a server-side Vertex AI / Gemini Veo proxy endpoint with billing enabled."
            },
            setupRequirement = "Deploy a Node.js/Cloud Run endpoint wrapping Veo API and paste its URL in Settings > Provider Endpoints."
        )
    }

    override suspend fun submitRenderJob(
        configuredEndpoint: String,
        prompt: String,
        aspectRatio: String,
        mode: String
    ): RemoteRenderResult {
        if (configuredEndpoint.isBlank()) {
            return RemoteRenderResult.Unavailable(
                providerName = providerName,
                reason = "Google Veo video rendering endpoint is not configured.",
                setupGuide = "Veo is a server-side long-running video API. Set your Veo proxy URL in Settings, or use the connected Gemini Storyboard + Nano Banana Keyframe Studio below."
            )
        }
        return postRenderJob(configuredEndpoint, providerName, mapOf(
            "provider" to "veo",
            "prompt" to prompt,
            "aspectRatio" to aspectRatio,
            "mode" to mode
        ))
    }
}

class KlingVideoAdapter : VideoProviderAdapter {
    override val id: String = "kling"
    override val providerName: String = "Kling AI"

    override fun getStatus(configuredEndpoint: String): ProviderStatusCard {
        val hasEndpoint = configuredEndpoint.isNotBlank()
        return ProviderStatusCard(
            id = id,
            name = providerName,
            capability = "Motion Cinema & Character Video",
            status = if (hasEndpoint) ProviderConnectionStatus.CONNECTED else ProviderConnectionStatus.BACKEND_REQUIRED,
            detail = if (hasEndpoint) {
                "Connected via custom provider proxy: $configuredEndpoint"
            } else {
                "Kling AI requires an official Kling API key hosted on your secure backend proxy."
            },
            setupRequirement = "Host a server proxy with your Kling API credentials and enter its URL in Settings."
        )
    }

    override suspend fun submitRenderJob(
        configuredEndpoint: String,
        prompt: String,
        aspectRatio: String,
        mode: String
    ): RemoteRenderResult {
        if (configuredEndpoint.isBlank()) {
            return RemoteRenderResult.Unavailable(
                providerName = providerName,
                reason = "Kling AI API proxy is not connected.",
                setupGuide = "Configure your official Kling AI backend proxy URL in Settings to submit live video renders."
            )
        }
        return postRenderJob(configuredEndpoint, providerName, mapOf(
            "provider" to "kling",
            "prompt" to prompt,
            "aspectRatio" to aspectRatio,
            "mode" to mode
        ))
    }
}

class RunwayVideoAdapter : VideoProviderAdapter {
    override val id: String = "runway"
    override val providerName: String = "Runway Gen-4"

    override fun getStatus(configuredEndpoint: String): ProviderStatusCard {
        val hasEndpoint = configuredEndpoint.isNotBlank()
        return ProviderStatusCard(
            id = id,
            name = providerName,
            capability = "Gen-4 Video-to-Video & Cinematic Edit",
            status = if (hasEndpoint) ProviderConnectionStatus.CONNECTED else ProviderConnectionStatus.BACKEND_REQUIRED,
            detail = if (hasEndpoint) {
                "Connected via custom provider proxy: $configuredEndpoint"
            } else {
                "Runway Gen-4 requires an official Runway API key stored on a secure server."
            },
            setupRequirement = "Configure a secure server endpoint with your Runway API key in Settings."
        )
    }

    override suspend fun submitRenderJob(
        configuredEndpoint: String,
        prompt: String,
        aspectRatio: String,
        mode: String
    ): RemoteRenderResult {
        if (configuredEndpoint.isBlank()) {
            return RemoteRenderResult.Unavailable(
                providerName = providerName,
                reason = "Runway Gen-4 API proxy is not connected.",
                setupGuide = "Enter your Runway API backend proxy URL in Settings to enable video-to-video rendering."
            )
        }
        return postRenderJob(configuredEndpoint, providerName, mapOf(
            "provider" to "runway",
            "prompt" to prompt,
            "aspectRatio" to aspectRatio,
            "mode" to mode
        ))
    }
}

class LyriaMusicAdapter : MusicProviderAdapter {
    override val id: String = "lyria"
    override val providerName: String = "Google Lyria"

    override fun getStatus(configuredEndpoint: String): ProviderStatusCard {
        val hasEndpoint = configuredEndpoint.isNotBlank()
        return ProviderStatusCard(
            id = id,
            name = providerName,
            capability = "Full-Track AI Audio Synthesis",
            status = if (hasEndpoint) ProviderConnectionStatus.CONNECTED else ProviderConnectionStatus.BACKEND_REQUIRED,
            detail = if (hasEndpoint) {
                "Connected to music synthesis endpoint: $configuredEndpoint"
            } else {
                "Lyria audio rendering requires a Vertex AI / Lyria server endpoint. Gemini Songwriter & Lyrics Studio is live now."
            },
            setupRequirement = "Configure your Lyria server proxy URL in Settings to synthesize WAV/MP3 audio tracks."
        )
    }

    override suspend fun submitMusicRender(
        configuredEndpoint: String,
        prompt: String,
        genre: String,
        mood: String,
        instrumentalOnly: Boolean
    ): RemoteRenderResult {
        if (configuredEndpoint.isBlank()) {
            return RemoteRenderResult.Unavailable(
                providerName = providerName,
                reason = "Google Lyria audio synthesis endpoint is not connected.",
                setupGuide = "Add a Lyria backend proxy URL in Settings for MP3/WAV synthesis. Meanwhile, Gemini Songwriter generates full Hausa/English lyrics, chords, BPM, and instrumentation live."
            )
        }
        return postRenderJob(configuredEndpoint, providerName, mapOf(
            "provider" to "lyria",
            "prompt" to prompt,
            "genre" to genre,
            "mood" to mood,
            "instrumentalOnly" to instrumentalOnly
        ))
    }
}

private suspend fun postRenderJob(
    endpointUrl: String,
    providerName: String,
    payload: Map<String, Any>
): RemoteRenderResult = withContext(Dispatchers.IO) {
    try {
        val jsonBody = JSONObject(payload).toString()
        val request = Request.Builder()
            .url(endpointUrl)
            .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        StudioHttpClient.client.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@withContext RemoteRenderResult.Failed(
                    providerName,
                    "HTTP ${response.code}: ${bodyStr.take(240).ifBlank { response.message }}"
                )
            }
            val parsed = runCatching { JSONObject(bodyStr) }.getOrNull()
            val mediaUrl = parsed?.optString("mediaUrl").orEmpty()
                .ifBlank { parsed?.optString("videoUrl").orEmpty() }
                .ifBlank { parsed?.optString("audioUrl").orEmpty() }
            val jobId = parsed?.optString("jobId").orEmpty().ifBlank { "job_${System.currentTimeMillis()}" }
            if (mediaUrl.isBlank()) {
                RemoteRenderResult.Failed(
                    providerName,
                    "Server responded HTTP ${response.code} without a mediaUrl/videoUrl/audioUrl."
                )
            } else {
                RemoteRenderResult.Success(mediaUrl, jobId, providerName)
            }
        }
    } catch (e: Exception) {
        RemoteRenderResult.Failed(
            providerName,
            e.localizedMessage ?: "Failed to reach $providerName backend endpoint."
        )
    }
}
