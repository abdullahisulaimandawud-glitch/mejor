package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.ChatAttachment
import com.example.ai.GeminiChatAdapter
import com.example.ai.GeminiChatCapability
import com.example.ai.GroundingSource
import com.example.ai.NanoBananaImageAdapter
import com.example.core.ExportResult
import com.example.core.MediaExporter
import com.example.data.ChatMessageDoc
import com.example.data.ChatThread
import com.example.data.DownloadMediaType
import com.example.data.LanguageMode
import com.example.data.ProjectCategory
import com.example.data.StudioRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(
    private val repository: StudioRepository,
    private val chatAdapter: GeminiChatAdapter,
    private val imageAdapter: NanoBananaImageAdapter,
    private val currentUserId: String
) : ViewModel() {

    val threads: StateFlow<UiState<List<ChatThread>>> = repository.observeChatThreads(currentUserId)
        .map<List<ChatThread>, UiState<List<ChatThread>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load chats"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _activeThreadId = MutableStateFlow<String?>(null)
    val activeThreadId: StateFlow<String?> = _activeThreadId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<UiState<List<ChatMessageDoc>>> = _activeThreadId
        .flatMapLatest { threadId ->
            if (threadId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeChatMessages(currentUserId, threadId)
                    .map<List<ChatMessageDoc>, UiState<List<ChatMessageDoc>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load messages"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    private val _languageMode = MutableStateFlow(LanguageMode.BILINGUAL)
    val languageMode: StateFlow<LanguageMode> = _languageMode.asStateFlow()

    private val _capability = MutableStateFlow(GeminiChatCapability.FAST_CHAT)
    val capability: StateFlow<GeminiChatCapability> = _capability.asStateFlow()

    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    private val _streamingThought = MutableStateFlow<String?>(null)
    val streamingThought: StateFlow<String?> = _streamingThought.asStateFlow()

    private val _messageImages = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val messageImages: StateFlow<Map<String, Bitmap>> = _messageImages.asStateFlow()

    private val _messageSources = MutableStateFlow<Map<String, List<GroundingSource>>>(emptyMap())
    val messageSources: StateFlow<Map<String, List<GroundingSource>>> = _messageSources.asStateFlow()

    private val _messageThoughts = MutableStateFlow<Map<String, String>>(emptyMap())
    val messageThoughts: StateFlow<Map<String, String>> = _messageThoughts.asStateFlow()

    private val _messagePdfReadyIds = MutableStateFlow<Set<String>>(emptySet())
    val messagePdfReadyIds: StateFlow<Set<String>> = _messagePdfReadyIds.asStateFlow()

    private val _latestPdfExport = MutableStateFlow<ExportResult?>(null)
    val latestPdfExport: StateFlow<ExportResult?> = _latestPdfExport.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _savedNotice = MutableStateFlow<String?>(null)
    val savedNotice: StateFlow<String?> = _savedNotice.asStateFlow()

    fun setLanguageMode(mode: LanguageMode) {
        _languageMode.value = mode
    }

    fun setCapability(cap: GeminiChatCapability) {
        _capability.value = cap
    }

    fun selectThread(threadId: String?) {
        _activeThreadId.value = threadId
        _errorBanner.value = null
    }

    fun startNewChat() {
        _activeThreadId.value = null
        _streamingText.value = null
        _streamingThought.value = null
        _errorBanner.value = null
        _latestPdfExport.value = null
    }

    fun deleteThread(threadId: String) {
        viewModelScope.launch {
            if (_activeThreadId.value == threadId) {
                _activeThreadId.value = null
            }
            repository.deleteChatThread(currentUserId, threadId)
        }
    }

    fun sendMessage(
        userText: String,
        attachedBitmap: Bitmap?,
        attachment: ChatAttachment? = null
    ) {
        val cleanText = userText.trim()
        if (cleanText.isBlank() && attachedBitmap == null && attachment == null) return
        if (_isSending.value) return

        val activeCap = _capability.value
        val promptToSend = cleanText.ifBlank {
            when {
                attachment != null -> "Analyze this file (${attachment.fileName}) and summarize key details in Hausa and English."
                else -> "Analyze this image and explain in Hausa and English."
            }
        }
        val userDisplayText = if (attachment != null) {
            "$promptToSend\n[Attached file: ${attachment.fileName}]"
        } else {
            promptToSend
        }

        viewModelScope.launch {
            _isSending.value = true
            _errorBanner.value = null
            _streamingText.value = if (activeCap == GeminiChatCapability.CREATE_IMAGE) {
                "Generating image with Nano Banana 2.1..."
            } else {
                ""
            }
            _streamingThought.value = null
            try {
                var threadId = _activeThreadId.value
                var isFirstTurn = false
                if (threadId.isNullOrBlank()) {
                    val created = repository.createChatThread(
                        title = promptToSend.take(48),
                        languageMode = _languageMode.value
                    )
                    threadId = created.getOrThrow()
                    _activeThreadId.value = threadId
                    isFirstTurn = true
                }

                val existingHistory = (messages.value as? UiState.Success)?.data
                    ?.map { it.role to it.text }
                    ?: emptyList()

                val userMsgId = repository.appendChatMessage(
                    threadId = threadId,
                    role = "USER",
                    text = userDisplayText,
                    imageIncluded = attachedBitmap != null || attachment != null,
                    newTitleIfFirst = if (isFirstTurn) promptToSend.take(48) else null
                ).getOrThrow()

                if (attachedBitmap != null) {
                    _messageImages.value = _messageImages.value + (userMsgId to attachedBitmap)
                }

                if (activeCap == GeminiChatCapability.CREATE_IMAGE) {
                    val generatedBitmap = imageAdapter.generateImage(
                        prompt = promptToSend,
                        aspectRatio = "1:1",
                        referenceBitmap = attachedBitmap,
                        useProQuality = false
                    )
                    val modelMsgId = repository.appendChatMessage(
                        threadId = threadId,
                        role = "MODEL",
                        text = "Generated image via Nano Banana 2.1 for prompt:\n\"$promptToSend\"",
                        imageIncluded = true
                    ).getOrThrow()
                    _messageImages.value = _messageImages.value + (modelMsgId to generatedBitmap)
                } else {
                    val replyBuilder = StringBuilder()
                    val thoughtBuilder = StringBuilder()
                    val collectedSources = linkedMapOf<String, GroundingSource>()

                    chatAdapter.streamAdvancedChat(
                        history = existingHistory,
                        userMessage = promptToSend,
                        attachedBitmap = attachedBitmap,
                        attachment = attachment,
                        languageMode = _languageMode.value,
                        capability = activeCap
                    ).collect { update ->
                        if (update.thoughtDelta.isNotEmpty()) {
                            thoughtBuilder.append(update.thoughtDelta)
                            _streamingThought.value = thoughtBuilder.toString()
                        }
                        if (update.textDelta.isNotEmpty()) {
                            replyBuilder.append(update.textDelta)
                        }
                        if (!update.codeSnippet.isNullOrEmpty()) {
                            replyBuilder.append(update.codeSnippet)
                        }
                        update.sources.forEach { src ->
                            collectedSources[src.uri] = src
                        }
                        _streamingText.value = replyBuilder.toString()
                    }

                    val finalReply = replyBuilder.toString().trim()
                    if (finalReply.isNotEmpty()) {
                        val modelMsgId = repository.appendChatMessage(
                            threadId = threadId,
                            role = "MODEL",
                            text = finalReply,
                            imageIncluded = false
                        ).getOrThrow()

                        if (collectedSources.isNotEmpty()) {
                            _messageSources.value = _messageSources.value + (modelMsgId to collectedSources.values.toList())
                        }
                        val thought = thoughtBuilder.toString().trim()
                        if (thought.isNotEmpty()) {
                            _messageThoughts.value = _messageThoughts.value + (modelMsgId to thought)
                        }
                        if (activeCap == GeminiChatCapability.GENERATE_PDF) {
                            _messagePdfReadyIds.value = _messagePdfReadyIds.value + modelMsgId
                        }
                    } else {
                        _errorBanner.value = "Gemini returned an empty response. Please try again."
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("ChatVM", "Chat timed out", e)
                _errorBanner.value = "Request timed out. Please check your connection and try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ChatVM", "Chat send failed", e)
                _errorBanner.value = e.localizedMessage ?: "Failed to reach Gemini AI."
            } finally {
                _streamingText.value = null
                _streamingThought.value = null
                _isSending.value = false
            }
        }
    }

    fun exportMessageToPdf(
        context: Context,
        title: String,
        bodyText: String,
        baseName: String,
        shareAfter: Boolean = false
    ) {
        viewModelScope.launch {
            val res = MediaExporter.savePdfDocumentToDevice(
                context = context,
                title = title,
                bodyText = bodyText,
                baseName = baseName
            )
            res.onSuccess { export ->
                _latestPdfExport.value = export
                repository.logDownload(
                    fileName = export.fileName,
                    mediaType = DownloadMediaType.SCRIPT,
                    provider = "Gemini PDF Studio",
                    localUri = export.uriString,
                    sizeBytes = export.sizeBytes
                )
                _savedNotice.value = "Saved PDF: ${export.fileName}"
                if (shareAfter) {
                    MediaExporter.sharePdfUri(context, export.uriString, title)
                }
            }.onFailure { err ->
                _errorBanner.value = err.localizedMessage ?: "Failed to generate PDF."
            }
        }
    }

    fun saveChatBitmapToDevice(context: Context, bitmap: Bitmap, promptTitle: String) {
        viewModelScope.launch {
            val res = MediaExporter.saveBitmapToDevice(
                context = context,
                bitmap = bitmap,
                baseName = promptTitle.ifBlank { "HausaAI_Chat_Image" }
            )
            res.onSuccess { export ->
                repository.logDownload(
                    fileName = export.fileName,
                    mediaType = DownloadMediaType.IMAGE,
                    provider = imageAdapter.providerName,
                    localUri = export.uriString,
                    sizeBytes = export.sizeBytes
                )
                _savedNotice.value = "Saved image to Pictures/HausaAIStudio"
            }.onFailure { err ->
                _errorBanner.value = err.localizedMessage ?: "Failed to save image."
            }
        }
    }

    fun saveMessageAsProject(prompt: String, reply: String, category: ProjectCategory = ProjectCategory.CHAT) {
        viewModelScope.launch {
            val res = repository.saveProject(
                title = reply.lineSequence().firstOrNull()?.take(48)?.ifBlank { "Hausa AI Script" } ?: "Hausa AI Script",
                category = category,
                prompt = prompt,
                outputSummary = reply,
                provider = if (category == ProjectCategory.IMAGE) imageAdapter.providerName else chatAdapter.providerName,
                language = _languageMode.value.name
            )
            _savedNotice.value = if (res.isSuccess) {
                "Saved to My Projects"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Could not save project"
            }
        }
    }

    fun clearNotices() {
        _errorBanner.value = null
        _savedNotice.value = null
    }

    companion object {
        fun provideFactory(
            repository: StudioRepository,
            chatAdapter: GeminiChatAdapter,
            imageAdapter: NanoBananaImageAdapter,
            userId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ChatViewModel(repository, chatAdapter, imageAdapter, userId) }
        }
    }
}
