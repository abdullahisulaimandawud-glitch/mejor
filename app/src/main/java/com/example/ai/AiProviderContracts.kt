package com.example.ai

import android.graphics.Bitmap
import com.example.data.LanguageMode
import kotlinx.coroutines.flow.Flow

enum class ProviderConnectionStatus(val badgeLabel: String) {
    CONNECTED("Connected"),
    BACKEND_REQUIRED("Backend Required"),
    BLAZE_REQUIRED("Blaze Plan / Quota")
}

data class ProviderStatusCard(
    val id: String,
    val name: String,
    val capability: String,
    val status: ProviderConnectionStatus,
    val detail: String,
    val setupRequirement: String
)

data class StoryboardScene(
    val sceneNumber: Int,
    val visualPrompt: String,
    val cameraMovement: String,
    val lighting: String,
    val hausaDialogue: String,
    val audioCues: String,
    val durationSec: Int
)

data class VideoProductionPlan(
    val title: String,
    val logline: String,
    val characterBible: String,
    val aspectRatio: String,
    val scenes: List<StoryboardScene>,
    val providerPayloadJson: String
)

data class SongComposition(
    val title: String,
    val genre: String,
    val mood: String,
    val bpm: Int,
    val musicalKey: String,
    val instruments: List<String>,
    val lyrics: String,
    val productionNotes: String,
    val styleTags: String = "$genre, $mood",
    val chordProgression: List<String> = listOf("Am", "F", "C", "G"),
    val vocalStyle: String = "Expressive Studio Lead",
    val durationSec: Int = 36
)

data class SubtitleCue(
    val timecode: String,
    val hausaText: String,
    val englishText: String
)

data class VideoEditPlan(
    val summary: String,
    val subtitles: List<SubtitleCue>,
    val soundDesignCues: List<String>,
    val colorGradeNotes: String
)

sealed interface RemoteRenderResult {
    data class Success(val mediaUrl: String, val jobId: String, val providerName: String) : RemoteRenderResult
    data class Unavailable(val providerName: String, val reason: String, val setupGuide: String) : RemoteRenderResult
    data class Failed(val providerName: String, val message: String) : RemoteRenderResult
}

enum class GeminiChatCapability(
    val label: String,
    val badge: String,
    val description: String
) {
    FAST_CHAT("Smart Chat", "Hausa + Vision", "Bilingual Hausa/English chat, vision & file Q&A"),
    DEEP_THINKING("Deep Think", "Reasoning", "High-effort Gemini 4 Hydrogen step-by-step reasoning"),
    WEB_SEARCH("Web Search", "Google Search", "Real-time answers grounded with Google Search sources"),
    URL_CONTEXT("URL Reader", "Web Links", "Analyze & summarize pasted webpage URLs directly"),
    CODE_EXECUTION("Code & Math", "Python Sandbox", "Write and run Python code & complex calculations"),
    CREATE_IMAGE("Create Image", "Nano Banana", "Generate studio images & portraits inside chat"),
    GENERATE_PDF("Generate PDF", "PDF Studio", "Draft a structured document & export a .pdf file")
}

data class GroundingSource(
    val title: String,
    val uri: String,
    val domain: String
)

class ChatAttachment(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray
)

data class ChatStreamUpdate(
    val textDelta: String = "",
    val thoughtDelta: String = "",
    val codeSnippet: String? = null,
    val sources: List<GroundingSource> = emptyList()
)

interface ChatProviderAdapter {
    val providerName: String
    fun streamChatReply(
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedBitmap: Bitmap?,
        languageMode: LanguageMode
    ): Flow<String>

    fun streamAdvancedChat(
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedBitmap: Bitmap?,
        attachment: ChatAttachment?,
        languageMode: LanguageMode,
        capability: GeminiChatCapability
    ): Flow<ChatStreamUpdate>
}

interface ImageProviderAdapter {
    val providerName: String
    suspend fun generateImage(
        prompt: String,
        aspectRatio: String,
        referenceBitmap: Bitmap?,
        useProQuality: Boolean
    ): Bitmap

    suspend fun editPhoto(
        inputBitmap: Bitmap,
        instruction: String
    ): Bitmap
}

interface VideoProviderAdapter {
    val id: String
    val providerName: String
    fun getStatus(configuredEndpoint: String): ProviderStatusCard
    suspend fun submitRenderJob(
        configuredEndpoint: String,
        prompt: String,
        aspectRatio: String,
        mode: String
    ): RemoteRenderResult
}

interface MusicProviderAdapter {
    val id: String
    val providerName: String
    fun getStatus(configuredEndpoint: String): ProviderStatusCard
    suspend fun submitMusicRender(
        configuredEndpoint: String,
        prompt: String,
        genre: String,
        mood: String,
        instrumentalOnly: Boolean
    ): RemoteRenderResult
}
