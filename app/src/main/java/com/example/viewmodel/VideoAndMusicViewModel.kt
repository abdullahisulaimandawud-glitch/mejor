package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.GeminiChatAdapter
import com.example.ai.KlingVideoAdapter
import com.example.ai.LyriaMusicAdapter
import com.example.ai.NanoBananaImageAdapter
import com.example.ai.RemoteRenderResult
import com.example.ai.RunwayVideoAdapter
import com.example.ai.SongComposition
import com.example.ai.VeoVideoAdapter
import com.example.ai.VideoEditPlan
import com.example.ai.VideoProductionPlan
import com.example.core.MediaExporter
import com.example.data.DownloadMediaType
import com.example.data.ProjectCategory
import com.example.data.StudioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class VideoAndMusicViewModel(
    private val repository: StudioRepository,
    private val geminiAdapter: GeminiChatAdapter,
    private val imageAdapter: NanoBananaImageAdapter
) : ViewModel() {

    private val veoAdapter = VeoVideoAdapter()
    private val klingAdapter = KlingVideoAdapter()
    private val runwayAdapter = RunwayVideoAdapter()
    private val lyriaAdapter = LyriaMusicAdapter()

    private val _videoPlanState = MutableStateFlow<UiState<VideoProductionPlan?>>(UiState.Success(null))
    val videoPlanState: StateFlow<UiState<VideoProductionPlan?>> = _videoPlanState.asStateFlow()

    private val _keyframeBitmap = MutableStateFlow<BitmapGenUiState>(BitmapGenUiState.Idle)
    val keyframeBitmap: StateFlow<BitmapGenUiState> = _keyframeBitmap.asStateFlow()

    private val _videoRenderResult = MutableStateFlow<RemoteRenderResult?>(null)
    val videoRenderResult: StateFlow<RemoteRenderResult?> = _videoRenderResult.asStateFlow()

    private val _isSubmittingVideoRender = MutableStateFlow(false)
    val isSubmittingVideoRender: StateFlow<Boolean> = _isSubmittingVideoRender.asStateFlow()

    private val _songState = MutableStateFlow<UiState<SongComposition?>>(UiState.Success(null))
    val songState: StateFlow<UiState<SongComposition?>> = _songState.asStateFlow()

    private val _musicRenderResult = MutableStateFlow<RemoteRenderResult?>(null)
    val musicRenderResult: StateFlow<RemoteRenderResult?> = _musicRenderResult.asStateFlow()

    private val _isSubmittingMusicRender = MutableStateFlow(false)
    val isSubmittingMusicRender: StateFlow<Boolean> = _isSubmittingMusicRender.asStateFlow()

    private val _videoEditPlanState = MutableStateFlow<UiState<VideoEditPlan?>>(UiState.Success(null))
    val videoEditPlanState: StateFlow<UiState<VideoEditPlan?>> = _videoEditPlanState.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun generateStoryboardPlan(
        prompt: String,
        mode: String,
        aspectRatio: String,
        environmentStyle: String,
        dialogueLanguage: String
    ) {
        if (prompt.isBlank()) {
            _videoPlanState.value = UiState.Error("Describe your scene or story first.")
            return
        }
        viewModelScope.launch {
            _videoPlanState.value = UiState.Loading
            _videoRenderResult.value = null
            try {
                val plan = geminiAdapter.generateVideoProductionPlan(
                    prompt = prompt,
                    mode = mode,
                    aspectRatio = aspectRatio,
                    environmentStyle = environmentStyle,
                    dialogueLanguage = dialogueLanguage
                )
                _videoPlanState.value = UiState.Success(plan)
            } catch (e: TimeoutCancellationException) {
                _videoPlanState.value = UiState.Error("Storyboard generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("VideoMusicVM", "Storyboard generation failed", e)
                _videoPlanState.value = UiState.Error(e.localizedMessage ?: "Failed to generate storyboard.")
            }
        }
    }

    fun generateSceneKeyframe(
        visualPrompt: String,
        aspectRatio: String,
        referenceBitmap: Bitmap?
    ) {
        viewModelScope.launch {
            _keyframeBitmap.value = BitmapGenUiState.Loading
            try {
                val bmp = imageAdapter.generateImage(
                    prompt = visualPrompt,
                    aspectRatio = aspectRatio,
                    referenceBitmap = referenceBitmap,
                    useProQuality = false
                )
                _keyframeBitmap.value = BitmapGenUiState.Success(bmp, visualPrompt, "Nano Banana Keyframe")
            } catch (e: TimeoutCancellationException) {
                _keyframeBitmap.value = BitmapGenUiState.Error("Keyframe generation timed out after 60s.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _keyframeBitmap.value = BitmapGenUiState.Error(e.localizedMessage ?: "Keyframe generation failed.")
            }
        }
    }

    fun submitExternalVideoRender(
        providerId: String,
        endpointUrl: String,
        prompt: String,
        aspectRatio: String,
        mode: String
    ) {
        if (prompt.isBlank()) {
            _feedback.value = "Enter a video prompt first."
            return
        }
        viewModelScope.launch {
            _isSubmittingVideoRender.value = true
            val adapter = when (providerId) {
                "kling" -> klingAdapter
                "runway" -> runwayAdapter
                else -> veoAdapter
            }
            _videoRenderResult.value = adapter.submitRenderJob(endpointUrl, prompt, aspectRatio, mode)
            _isSubmittingVideoRender.value = false
        }
    }

    fun exportVideoPlan(context: Context, plan: VideoProductionPlan, prompt: String) {
        viewModelScope.launch {
            val scriptText = buildString {
                appendLine("HAUSA AI VIDEO GENERATOR — PRODUCTION SCRIPT")
                appendLine("Title: ${plan.title}")
                appendLine("Aspect Ratio: ${plan.aspectRatio}")
                appendLine("Logline: ${plan.logline}")
                appendLine("Character Bible: ${plan.characterBible}")
                appendLine()
                plan.scenes.forEach { s ->
                    appendLine("--- SCENE ${s.sceneNumber} (${s.durationSec}s) ---")
                    appendLine("Visual: ${s.visualPrompt}")
                    appendLine("Camera: ${s.cameraMovement}")
                    appendLine("Lighting: ${s.lighting}")
                    appendLine("Dialogue: ${s.hausaDialogue}")
                    appendLine("Audio Cues: ${s.audioCues}")
                    appendLine()
                }
                appendLine("=== PROVIDER ADAPTER JSON SPEC ===")
                appendLine(plan.providerPayloadJson)
            }
            val exported = MediaExporter.saveTextDocumentToDevice(context, scriptText, plan.title, "txt")
            exported.onSuccess { res ->
                repository.logDownload(
                    fileName = res.fileName,
                    mediaType = DownloadMediaType.VIDEO_SPEC,
                    provider = "Gemini Director + Veo Spec",
                    localUri = res.uriString,
                    sizeBytes = res.sizeBytes
                )
                repository.saveProject(
                    title = plan.title,
                    category = ProjectCategory.VIDEO_SCRIPT,
                    prompt = prompt,
                    outputSummary = scriptText.take(11500),
                    provider = "Gemini Director",
                    aspectRatio = plan.aspectRatio
                )
                _feedback.value = "Production script saved to Downloads & My Projects"
            }.onFailure { err ->
                _feedback.value = "Export failed: ${err.localizedMessage}"
            }
        }
    }

    fun composeSong(
        prompt: String,
        genre: String,
        mood: String,
        language: String,
        instrumentalOnly: Boolean
    ) {
        if (prompt.isBlank()) {
            _songState.value = UiState.Error("Describe your song theme or beat first.")
            return
        }
        viewModelScope.launch {
            _songState.value = UiState.Loading
            _musicRenderResult.value = null
            try {
                val song = geminiAdapter.generateSongComposition(
                    prompt = prompt,
                    genre = genre,
                    mood = mood,
                    language = language,
                    instrumentalOnly = instrumentalOnly
                )
                _songState.value = UiState.Success(song)
            } catch (e: TimeoutCancellationException) {
                _songState.value = UiState.Error("Song composition timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("VideoMusicVM", "Song composition failed", e)
                _songState.value = UiState.Error(e.localizedMessage ?: "Failed to compose song.")
            }
        }
    }

    fun submitExternalMusicRender(
        endpointUrl: String,
        prompt: String,
        genre: String,
        mood: String,
        instrumentalOnly: Boolean
    ) {
        viewModelScope.launch {
            _isSubmittingMusicRender.value = true
            _musicRenderResult.value = lyriaAdapter.submitMusicRender(
                configuredEndpoint = endpointUrl,
                prompt = prompt,
                genre = genre,
                mood = mood,
                instrumentalOnly = instrumentalOnly
            )
            _isSubmittingMusicRender.value = false
        }
    }

    fun exportSongLyrics(context: Context, song: SongComposition, prompt: String) {
        viewModelScope.launch {
            val content = buildString {
                appendLine("HAUSA AI MUSIC STUDIO")
                appendLine("Title: ${song.title}")
                appendLine("Genre: ${song.genre} | Mood: ${song.mood}")
                appendLine("Tempo: ${song.bpm} BPM | Key: ${song.musicalKey}")
                appendLine("Instruments: ${song.instruments.joinToString(", ")}")
                appendLine()
                appendLine("=== LYRICS & ARRANGEMENT ===")
                appendLine(song.lyrics)
                appendLine()
                appendLine("=== PRODUCTION NOTES ===")
                appendLine(song.productionNotes)
            }
            val exported = MediaExporter.saveTextDocumentToDevice(context, content, song.title, "txt")
            exported.onSuccess { res ->
                repository.logDownload(
                    fileName = res.fileName,
                    mediaType = DownloadMediaType.LYRICS,
                    provider = "Gemini Songwriter",
                    localUri = res.uriString,
                    sizeBytes = res.sizeBytes
                )
                repository.saveProject(
                    title = song.title,
                    category = ProjectCategory.MUSIC,
                    prompt = prompt,
                    outputSummary = content.take(11500),
                    provider = "Gemini Songwriter"
                )
                _feedback.value = "Song lyrics saved to Downloads & My Projects"
            }.onFailure { err ->
                _feedback.value = "Export failed: ${err.localizedMessage}"
            }
        }
    }

    fun generateVideoEditPlan(videoDescription: String, targetMood: String) {
        if (videoDescription.isBlank()) {
            _videoEditPlanState.value = UiState.Error("Describe what happens in the video clip to generate bilingual subtitles and sound cues.")
            return
        }
        viewModelScope.launch {
            _videoEditPlanState.value = UiState.Loading
            try {
                val plan = geminiAdapter.generateVideoEditPlan(videoDescription, targetMood)
                _videoEditPlanState.value = UiState.Success(plan)
            } catch (e: TimeoutCancellationException) {
                _videoEditPlanState.value = UiState.Error("Subtitle generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _videoEditPlanState.value = UiState.Error(e.localizedMessage ?: "Failed to generate edit plan.")
            }
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    companion object {
        fun provideFactory(
            repository: StudioRepository,
            geminiAdapter: GeminiChatAdapter,
            imageAdapter: NanoBananaImageAdapter
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { VideoAndMusicViewModel(repository, geminiAdapter, imageAdapter) }
        }
    }
}
