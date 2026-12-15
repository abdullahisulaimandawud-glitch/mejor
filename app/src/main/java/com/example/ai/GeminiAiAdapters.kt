package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.LanguageMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.CodeExecutionResultPart
import com.google.firebase.ai.type.ExecutableCodePart
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAiAdapters"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
        val msg = e.message.orEmpty().lowercase()
        if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
            TRANSIENT_PHRASES.any { it in msg }
    }
    return false
}

class GeminiChatAdapter : ChatProviderAdapter {
    override val providerName: String = "Gemini 4 Hydrogen"

    private val systemPrompt = content {
        text(
            """
            You are the intelligent creative AI assistant inside HAUSA AI VIDEO GENERATOR.
            - You speak and understand fluent standard Hausa (including Nigerian Hausa idioms, proverbs/karin magana, respectful greetings like Sannu, Barka da zuwa, Ina kwana, and Kannywood film/music culture), as well as English and Nigerian Pidgin.
            - Match the user's requested language mode, or respond naturally in Hausa when greeted in Hausa.
            - Help creators write compelling video scripts, film prompts, stories, song lyrics, educational explanations, code/math analysis, web research, PDF documents, and visual concepts.
            - Keep answers clear, creative, accurate, and grounded in reality.
            """.trimIndent()
        )
    }

    private fun buildChatModel(
        modelName: String,
        level: ThinkingLevel,
        includeThoughts: Boolean = false,
        tools: List<Tool>? = null
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            tools = tools,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                    if (includeThoughts) {
                        this.includeThoughts = true
                    }
                }
            }
        )

    private val primaryChatModel by lazy {
        buildChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val deepThinkingModel by lazy {
        buildChatModel("gemini-4-hydrogen", ThinkingLevel.HIGH, includeThoughts = true)
    }

    private val searchChatModel by lazy {
        buildChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, tools = listOf(Tool.googleSearch()))
    }

    private val urlContextChatModel by lazy {
        buildChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, tools = listOf(Tool.urlContext()))
    }

    private val codeExecutionChatModel by lazy {
        buildChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, tools = listOf(Tool.codeExecution()))
    }

    private val fallbackChatModel by lazy {
        buildChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun selectPrimaryModel(capability: GeminiChatCapability): GenerativeModel = when (capability) {
        GeminiChatCapability.DEEP_THINKING -> deepThinkingModel
        GeminiChatCapability.WEB_SEARCH -> searchChatModel
        GeminiChatCapability.URL_CONTEXT -> urlContextChatModel
        GeminiChatCapability.CODE_EXECUTION -> codeExecutionChatModel
        GeminiChatCapability.FAST_CHAT,
        GeminiChatCapability.CREATE_IMAGE,
        GeminiChatCapability.GENERATE_PDF -> primaryChatModel
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryChatModel,
        fallback: GenerativeModel = fallbackChatModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override fun streamChatReply(
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedBitmap: Bitmap?,
        languageMode: LanguageMode
    ): Flow<String> = streamAdvancedChat(
        history = history,
        userMessage = userMessage,
        attachedBitmap = attachedBitmap,
        attachment = null,
        languageMode = languageMode,
        capability = GeminiChatCapability.FAST_CHAT
    ).mapNotNull { it.textDelta.takeIf { d -> d.isNotEmpty() } }

    override fun streamAdvancedChat(
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedBitmap: Bitmap?,
        attachment: ChatAttachment?,
        languageMode: LanguageMode,
        capability: GeminiChatCapability
    ): Flow<ChatStreamUpdate> = flow {
        val langInstruction = when (languageMode) {
            LanguageMode.HAUSA -> "Respond in fluent, natural Nigerian Hausa."
            LanguageMode.ENGLISH -> "Respond in clear, natural English."
            LanguageMode.BILINGUAL -> "Respond naturally matching the user's language (Hausa or English), and provide helpful bilingual clarity when useful."
        }
        val modeGuide = when (capability) {
            GeminiChatCapability.GENERATE_PDF ->
                "Format the response as a clean, publication-ready document suitable for PDF export: start with a clear Title on line 1, followed by structured sections and concise headings (avoid raw markdown clutter)."
            GeminiChatCapability.DEEP_THINKING ->
                "Think deeply and provide a thorough, well-reasoned answer."
            GeminiChatCapability.WEB_SEARCH ->
                "Use Google Search grounding for accurate, up-to-date facts."
            GeminiChatCapability.URL_CONTEXT ->
                "Read and synthesize the referenced webpage URL(s) thoroughly."
            GeminiChatCapability.CODE_EXECUTION ->
                "Use Python code execution whenever helpful to compute exact answers or verify results."
            else -> ""
        }

        val mappedHistory = history.takeLast(14).map { (role, msg) ->
            content(if (role == "MODEL") "model" else "user") { text(msg) }
        }

        val inputContent = content("user") {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            if (attachment != null) {
                inlineData(attachment.bytes, attachment.mimeType)
            }
            val directive = listOfNotNull(langInstruction, modeGuide.takeIf { it.isNotBlank() }).joinToString(" ")
            text("[$directive]\n$userMessage")
        }

        val selectedPrimary = selectPrimaryModel(capability)
        val timeoutMs = if (capability == GeminiChatCapability.DEEP_THINKING) 45_000L else PRIMARY_TIMEOUT_MS

        var emittedAny = false
        suspend fun collectStream(model: GenerativeModel) {
            val chat = model.startChat(history = mappedHistory)
            chat.sendMessageStream(inputContent).collect { chunk ->
                val textDelta = chunk.text.orEmpty()
                val thoughtDelta = chunk.thoughtSummary.orEmpty()
                val candidate = chunk.candidates.firstOrNull()

                val codeParts = candidate?.content?.parts.orEmpty().mapNotNull { part ->
                    when (part) {
                        is ExecutableCodePart -> "\n\n[${part.language.uppercase()} CODE]\n${part.code}\n"
                        is CodeExecutionResultPart -> "\n[EXECUTION RESULT (${part.outcome})]\n${part.output}\n"
                        else -> null
                    }
                }.joinToString("")

                val sources = candidate?.groundingMetadata?.groundingChunks.orEmpty()
                    .mapNotNull { it.web }
                    .map { web ->
                        val safeUri = web.uri.orEmpty()
                        val safeDomain = web.domain.orEmpty()
                        val safeTitle = web.title.orEmpty().ifBlank { safeDomain.ifBlank { safeUri } }
                        GroundingSource(
                            title = safeTitle,
                            uri = safeUri,
                            domain = safeDomain
                        )
                    }
                    .filter { it.uri.isNotBlank() }

                if (textDelta.isNotEmpty() || thoughtDelta.isNotEmpty() || codeParts.isNotEmpty() || sources.isNotEmpty()) {
                    emittedAny = true
                    emit(
                        ChatStreamUpdate(
                            textDelta = textDelta,
                            thoughtDelta = thoughtDelta,
                            codeSnippet = codeParts.takeIf { it.isNotEmpty() },
                            sources = sources
                        )
                    )
                }
            }
        }

        try {
            withTimeout(timeoutMs) {
                collectStream(selectedPrimary)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (emittedAny) throw e
            Log.w(TAG, "Streaming timed out before first token; retrying fallback", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStream(fallbackChatModel)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAny || !isTransientAiFailure(e)) throw e
            Log.w(TAG, "Streaming failed transiently before output; retrying fallback", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStream(fallbackChatModel)
            }
        }
    }

    // Structured Video Storyboard & Director Plan via Gemini JSON Schema
    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Production title"),
            "logline" to Schema.string("Concise film logline"),
            "characterBible" to Schema.string("Character consistency details: appearance, wardrobe, facial features"),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sceneNumber" to Schema.integer("1-based scene number"),
                        "visualPrompt" to Schema.string("Detailed photorealistic prompt for video/keyframe generation"),
                        "cameraMovement" to Schema.string("Cinematic camera move, e.g., slow dolly in, crane shot"),
                        "lighting" to Schema.string("Lighting and atmosphere description"),
                        "hausaDialogue" to Schema.string("Spoken Hausa or English dialogue line"),
                        "audioCues" to Schema.string("Synchronized ambient and score cues"),
                        "durationSec" to Schema.integer("Suggested clip duration in seconds")
                    )
                ),
                description = "3 to 4 sequential cinematic scenes"
            )
        )
    )

    private fun storyboardConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = storyboardSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryStoryboardModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = storyboardConfig(ThinkingLevel.LOW))
    }
    private val fallbackStoryboardModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = storyboardConfig(ThinkingLevel.MINIMAL))
    }

    suspend fun generateVideoProductionPlan(
        prompt: String,
        mode: String,
        aspectRatio: String,
        environmentStyle: String,
        dialogueLanguage: String
    ): VideoProductionPlan {
        val fullPrompt = """
            Create a professional AI video production storyboard plan.
            Mode: $mode
            Aspect Ratio: $aspectRatio
            Environment & Culture: $environmentStyle
            Dialogue Language: $dialogueLanguage
            Concept: $prompt
            Generate 3 realistic, deeply detailed scenes with consistent human character descriptions, natural facial expressions, authentic African/Hausa setting details, cinematic camera direction, and synchronized dialogue/audio cues.
        """.trimIndent()

        val jsonStr = runWithFallback(primaryStoryboardModel, fallbackStoryboardModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        val json = JSONObject(jsonStr)
        val scenesArr = json.getJSONArray("scenes")
        val scenes = (0 until scenesArr.length()).map { idx ->
            val obj = scenesArr.getJSONObject(idx)
            StoryboardScene(
                sceneNumber = obj.optInt("sceneNumber", idx + 1),
                visualPrompt = obj.optString("visualPrompt", ""),
                cameraMovement = obj.optString("cameraMovement", "Smooth dolly"),
                lighting = obj.optString("lighting", "Golden hour"),
                hausaDialogue = obj.optString("hausaDialogue", ""),
                audioCues = obj.optString("audioCues", ""),
                durationSec = obj.optInt("durationSec", 6)
            )
        }
        return VideoProductionPlan(
            title = json.optString("title", "Hausa Cinema Scene"),
            logline = json.optString("logline", ""),
            characterBible = json.optString("characterBible", ""),
            aspectRatio = aspectRatio,
            scenes = scenes,
            providerPayloadJson = json.toString(2)
        )
    }

    // Structured Music & Lyrics Composition (Suno-style arrangement)
    private val songSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Song title"),
            "bpm" to Schema.integer("Tempo in BPM between 72 and 148"),
            "musicalKey" to Schema.string("Musical key, e.g., A Minor, C Major, D Minor"),
            "styleTags" to Schema.string("Comma-separated music style tags, e.g. Afrobeats, Kalangu, Warm Synth, Male Vocal"),
            "vocalStyle" to Schema.string("Vocal delivery style, e.g., Soulful Hausa Baritone, Energetic Afrobeats Hook"),
            "chordProgression" to Schema.array(Schema.string(), "4 chord symbols for the main progression, e.g. Am, F, C, G"),
            "instruments" to Schema.array(Schema.string(), "List of instruments including traditional and modern"),
            "lyrics" to Schema.string("Full structured song lyrics with [Intro], [Verse 1], [Chorus], [Verse 2], [Bridge], [Outro]"),
            "productionNotes" to Schema.string("Vocal delivery, groove, and mixing arrangement notes")
        )
    )

    private fun songConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = songSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primarySongModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = songConfig(ThinkingLevel.LOW))
    }
    private val fallbackSongModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = songConfig(ThinkingLevel.MINIMAL))
    }

    suspend fun generateSongComposition(
        prompt: String,
        genre: String,
        mood: String,
        language: String,
        instrumentalOnly: Boolean,
        customTitle: String = "",
        customLyrics: String = "",
        styleTags: String = ""
    ): SongComposition {
        val effectiveStyle = styleTags.ifBlank { "$genre, $mood" }
        val fullPrompt = buildString {
            appendLine("Compose a complete Suno-grade studio music arrangement.")
            appendLine("Genre & Style Tags: $effectiveStyle")
            appendLine("Mood: $mood")
            appendLine("Language: $language")
            appendLine("Instrumental Only: $instrumentalOnly")
            if (customTitle.isNotBlank()) {
                appendLine("Use Song Title: $customTitle")
            }
            if (customLyrics.isNotBlank() && !instrumentalOnly) {
                appendLine("Preserve and musically structure these user-written lyrics with [Verse]/[Chorus] cues:")
                appendLine(customLyrics)
            } else if (instrumentalOnly) {
                appendLine("Provide structured instrumental section cues ([Intro Groove], [Kalangu Solo], [Main Drop], [Outro]) in the lyrics field instead of sung words.")
            } else {
                appendLine("Write authentic, catchy, rhythmic song lyrics with [Intro], [Verse 1], [Chorus], [Verse 2], [Bridge], [Outro] tags in $language.")
            }
            appendLine("Theme/Prompt: $prompt")
            appendLine("Provide a realistic 4-chord progression like [\"Am\", \"F\", \"C\", \"G\"] matching the musicalKey.")
        }

        val jsonStr = runWithFallback(primarySongModel, fallbackSongModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        val json = JSONObject(jsonStr)
        val instArr = json.optJSONArray("instruments")
        val instruments = if (instArr != null) {
            (0 until instArr.length()).map { instArr.getString(it) }
        } else {
            listOf("Kalangu Talking Drum", "Afrobeats Percussion", "Warm Synth Bass", "Lead Keys")
        }
        val chordArr = json.optJSONArray("chordProgression")
        val chords = if (chordArr != null && chordArr.length() > 0) {
            (0 until chordArr.length()).map { chordArr.getString(it) }
        } else {
            listOf("Am", "F", "C", "G")
        }
        val bpmVal = json.optInt("bpm", 104).coerceIn(72, 150)
        return SongComposition(
            title = customTitle.ifBlank { json.optString("title", "Hausa Studio Track") },
            genre = genre,
            mood = mood,
            bpm = bpmVal,
            musicalKey = json.optString("musicalKey", "A Minor"),
            instruments = instruments,
            lyrics = if (customLyrics.isNotBlank() && !instrumentalOnly) customLyrics else json.optString("lyrics", ""),
            productionNotes = json.optString("productionNotes", ""),
            styleTags = json.optString("styleTags", effectiveStyle).ifBlank { effectiveStyle },
            chordProgression = chords,
            vocalStyle = json.optString("vocalStyle", if (instrumentalOnly) "Instrumental" else "Expressive Lead Vocal"),
            durationSec = 36
        )
    }

    suspend fun draftSongLyrics(
        topic: String,
        styleTags: String,
        language: String
    ): String {
        val lyricPrompt = """
            Write catchy, authentic, rhythmic song lyrics formatted for an AI music studio.
            Include clear section tags: [Intro], [Verse 1], [Chorus], [Verse 2], [Bridge], [Outro].
            Style/Genre: $styleTags
            Language: $language
            Topic/Story: $topic
            Return ONLY the formatted lyrics with section tags (no preamble).
        """.trimIndent()
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(lyricPrompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString().trim()
        }
    }

    // Structured Video Edit Subtitle & Sound Cue Plan
    private val videoEditSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string("Brief editorial direction summary"),
            "subtitles" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timecode" to Schema.string("e.g. 00:00 - 00:04"),
                        "hausaText" to Schema.string("Hausa subtitle line"),
                        "englishText" to Schema.string("English subtitle line")
                    )
                )
            ),
            "soundDesignCues" to Schema.array(Schema.string(), "Music and SFX cues"),
            "colorGradeNotes" to Schema.string("LUT / color grading recommendation")
        )
    )

    private fun videoEditConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = videoEditSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryVideoEditModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = videoEditConfig(ThinkingLevel.LOW))
    }
    private val fallbackVideoEditModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = videoEditConfig(ThinkingLevel.MINIMAL))
    }

    suspend fun generateVideoEditPlan(
        videoDescription: String,
        targetMood: String
    ): VideoEditPlan {
        val fullPrompt = """
            Generate bilingual Hausa & English subtitle cues, sound design SFX/music cues, and cinematic color grading notes for this video clip:
            Description: $videoDescription
            Desired Aesthetic/Mood: $targetMood
        """.trimIndent()

        val jsonStr = runWithFallback(primaryVideoEditModel, fallbackVideoEditModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        val json = JSONObject(jsonStr)
        val subsArr = json.getJSONArray("subtitles")
        val subs = (0 until subsArr.length()).map { i ->
            val o = subsArr.getJSONObject(i)
            SubtitleCue(
                timecode = o.optString("timecode", "00:00"),
                hausaText = o.optString("hausaText", ""),
                englishText = o.optString("englishText", "")
            )
        }
        val cuesArr = json.getJSONArray("soundDesignCues")
        val cues = (0 until cuesArr.length()).map { cuesArr.getString(it) }
        return VideoEditPlan(
            summary = json.optString("summary", ""),
            subtitles = subs,
            soundDesignCues = cues,
            colorGradeNotes = json.optString("colorGradeNotes", "")
        )
    }
}

class NanoBananaImageAdapter : ImageProviderAdapter {
    override val providerName: String = "Nano Banana 2.1"

    private fun mapAspectRatio(ratio: String): AspectRatio = when (ratio) {
        "16:9" -> AspectRatio.LANDSCAPE_16x9
        "9:16" -> AspectRatio.PORTRAIT_9x16
        "4:3" -> AspectRatio.LANDSCAPE_4x3
        "3:4" -> AspectRatio.PORTRAIT_3x4
        else -> AspectRatio.SQUARE_1x1
    }

    private fun createImageModel(aspectRatio: String, useProQuality: Boolean): GenerativeModel {
        val modelName = if (useProQuality) "gemini-3-pro-image" else "gemini-nano-banana-2.1"
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(mapAspectRatio(aspectRatio))
                .build()
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config
        )
    }

    override suspend fun generateImage(
        prompt: String,
        aspectRatio: String,
        referenceBitmap: Bitmap?,
        useProQuality: Boolean
    ): Bitmap {
        val model = createImageModel(aspectRatio, useProQuality)
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = if (referenceBitmap != null) {
                model.generateContent(
                    content {
                        image(referenceBitmap)
                        text(prompt)
                    }
                )
            } else {
                model.generateContent(prompt)
            }
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image
                ?: throw IllegalStateException("No image was returned by Nano Banana.")
        }
    }

    override suspend fun editPhoto(
        inputBitmap: Bitmap,
        instruction: String
    ): Bitmap {
        val model = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = model.generateContent(
                content {
                    image(inputBitmap)
                    text(instruction)
                }
            )
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image
                ?: throw IllegalStateException("Photo edit did not return an edited image.")
        }
    }
}
