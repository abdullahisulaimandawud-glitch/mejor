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
import com.example.audio.StudioSynthEngine
import com.example.core.MediaExporter
import com.example.data.DownloadMediaType
import com.example.data.ProjectCategory
import com.example.data.StudioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class SunoTrackItem(
    val id: String,
    val title: String,
    val styleTags: String,
    val prompt: String,
    val song: SongComposition,
    val wavFile: File?,
    val waveform: List<Float>,
    val durationMs: Long,
    val coverBitmap: Bitmap?,
    val variationLabel: String,
    val createdAtMs: Long
)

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

    private val _sunoTracks = MutableStateFlow<List<SunoTrackItem>>(emptyList())
    val sunoTracks: StateFlow<List<SunoTrackItem>> = _sunoTracks.asStateFlow()

    private val _selectedSunoTrackId = MutableStateFlow<String?>(null)
    val selectedSunoTrackId: StateFlow<String?> = _selectedSunoTrackId.asStateFlow()

    private val _isDraftingLyrics = MutableStateFlow(false)
    val isDraftingLyrics: StateFlow<Boolean> = _isDraftingLyrics.asStateFlow()

    private val _draftedLyrics = MutableStateFlow<String?>(null)
    val draftedLyrics: StateFlow<String?> = _draftedLyrics.asStateFlow()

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

    fun draftCustomLyrics(topic: String, styleTags: String, language: String) {
        if (topic.isBlank()) {
            _feedback.value = "Enter a song topic or title before drafting AI lyrics."
            return
        }
        viewModelScope.launch {
            _isDraftingLyrics.value = true
            try {
                val drafted = geminiAdapter.draftSongLyrics(
                    topic = topic,
                    styleTags = styleTags.ifBlank { "Afrobeats, Traditional Hausa" },
                    language = language
                )
                _draftedLyrics.value = drafted
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedback.value = "Lyrics draft failed: ${e.localizedMessage ?: "Try again"}"
            } finally {
                _isDraftingLyrics.value = false
            }
        }
    }

    fun clearDraftedLyrics() {
        _draftedLyrics.value = null
    }

    fun selectSunoTrack(trackId: String) {
        _selectedSunoTrackId.value = trackId
        _sunoTracks.value.firstOrNull { it.id == trackId }?.let {
            _songState.value = UiState.Success(it.song)
        }
    }

    fun createSunoTracks(
        context: Context,
        isCustomMode: Boolean,
        prompt: String,
        customLyrics: String,
        customTitle: String,
        styleTags: String,
        genre: String,
        mood: String,
        language: String,
        instrumentalOnly: Boolean
    ) {
        val effectivePrompt = if (isCustomMode) {
            listOf(customTitle, styleTags, prompt, customLyrics.take(240)).filter { it.isNotBlank() }.joinToString(" • ")
        } else {
            prompt
        }
        if (effectivePrompt.isBlank()) {
            _songState.value = UiState.Error(
                if (isCustomMode) "Enter lyrics, title, or style tags first." else "Describe your song idea first."
            )
            return
        }

        viewModelScope.launch {
            _songState.value = UiState.Loading
            _musicRenderResult.value = null
            try {
                val baseSong = geminiAdapter.generateSongComposition(
                    prompt = effectivePrompt,
                    genre = genre,
                    mood = mood,
                    language = language,
                    instrumentalOnly = instrumentalOnly,
                    customTitle = if (isCustomMode) customTitle.trim() else "",
                    customLyrics = if (isCustomMode && !instrumentalOnly) customLyrics.trim() else "",
                    styleTags = styleTags.trim()
                )

                val altSong = baseSong.copy(
                    bpm = (baseSong.bpm + 4).coerceIn(74, 150),
                    productionNotes = "Alternate Mix (v2): Brighter syncopated percussion, lifted octave lead & dynamic chorus drop. ${baseSong.productionNotes}"
                )

                val v1SynthJob = async { StudioSynthEngine.synthesizeTrack(context, baseSong, variationSeed = 1) }
                val v2SynthJob = async { StudioSynthEngine.synthesizeTrack(context, altSong, variationSeed = 2) }
                val coverJob = async {
                    runCatching {
                        imageAdapter.generateImage(
                            prompt = "Square music album cover art for '${baseSong.title}', style: ${baseSong.styleTags}, vibrant neon cyber African aesthetic, ultra clean typography-free artwork",
                            aspectRatio = "1:1",
                            referenceBitmap = null,
                            useProQuality = false
                        )
                    }.getOrNull()
                }

                val v1Audio = v1SynthJob.await()
                val v2Audio = v2SynthJob.await()
                val coverBmp = coverJob.await()
                val now = System.currentTimeMillis()
                val resolvedTags = baseSong.styleTags.ifBlank { "$genre, $mood" }

                val trackV1 = SunoTrackItem(
                    id = UUID.randomUUID().toString(),
                    title = baseSong.title,
                    styleTags = resolvedTags,
                    prompt = effectivePrompt,
                    song = baseSong.copy(durationSec = (v1Audio.durationMs / 1000L).toInt()),
                    wavFile = v1Audio.wavFile,
                    waveform = v1Audio.waveform,
                    durationMs = v1Audio.durationMs,
                    coverBitmap = coverBmp,
                    variationLabel = "v1 • Studio Synth",
                    createdAtMs = now
                )
                val trackV2 = SunoTrackItem(
                    id = UUID.randomUUID().toString(),
                    title = "${baseSong.title} (Alt Mix)",
                    styleTags = resolvedTags,
                    prompt = effectivePrompt,
                    song = altSong.copy(durationSec = (v2Audio.durationMs / 1000L).toInt()),
                    wavFile = v2Audio.wavFile,
                    waveform = v2Audio.waveform,
                    durationMs = v2Audio.durationMs,
                    coverBitmap = coverBmp,
                    variationLabel = "v2 • Alt Groove",
                    createdAtMs = now + 1
                )

                _sunoTracks.value = listOf(trackV1, trackV2) + _sunoTracks.value
                _selectedSunoTrackId.value = trackV1.id
                _songState.value = UiState.Success(trackV1.song)
            } catch (e: TimeoutCancellationException) {
                _songState.value = UiState.Error("Song generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("VideoMusicVM", "Suno-style song creation failed", e)
                _songState.value = UiState.Error(e.localizedMessage ?: "Failed to create song variations.")
            }
        }
    }

    fun exportSunoWav(context: Context, track: SunoTrackItem) {
        val wavFile = track.wavFile
        if (wavFile == null || !wavFile.exists()) {
            _feedback.value = "Audio file is not ready yet."
            return
        }
        viewModelScope.launch {
            val res = MediaExporter.saveWavAudioToDevice(context, wavFile, track.title)
            res.onSuccess { exported ->
                repository.logDownload(
                    fileName = exported.fileName,
                    mediaType = DownloadMediaType.LYRICS,
                    provider = "Hausa Studio Audio (WAV)",
                    localUri = exported.uriString,
                    sizeBytes = exported.sizeBytes
                )
                _feedback.value = "WAV audio saved to Downloads: ${exported.fileName}"
            }.onFailure { err ->
                _feedback.value = "Audio export failed: ${err.localizedMessage}"
            }
        }
    }

    fun saveSunoTrackProject(track: SunoTrackItem) {
        viewModelScope.launch {
            val s = track.song
            val summary = buildString {
                appendLine("${s.genre} • ${s.mood} • ${s.bpm} BPM • ${s.musicalKey}")
                appendLine("Style: ${track.styleTags}")
                appendLine("Chords: ${s.chordProgression.joinToString(" - ")}")
                appendLine()
                appendLine(s.lyrics)
            }
            repository.saveProject(
                title = track.title,
                category = ProjectCategory.MUSIC,
                prompt = track.prompt,
                outputSummary = summary.take(11500),
                provider = "Hausa Suno Studio",
                language = s.vocalStyle
            )
            _feedback.value = "Saved \"${track.title}\" to My Projects"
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
                appendLine("Style Tags: ${song.styleTags}")
                appendLine("Tempo: ${song.bpm} BPM | Key: ${song.musicalKey}")
                appendLine("Chords: ${song.chordProgression.joinToString(" - ")}")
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
