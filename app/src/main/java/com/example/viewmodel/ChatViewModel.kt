package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.GeminiChatAdapter
import com.example.data.ChatMessageDoc
import com.example.data.ChatThread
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

    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _savedNotice = MutableStateFlow<String?>(null)
    val savedNotice: StateFlow<String?> = _savedNotice.asStateFlow()

    fun setLanguageMode(mode: LanguageMode) {
        _languageMode.value = mode
    }

    fun selectThread(threadId: String?) {
        _activeThreadId.value = threadId
        _errorBanner.value = null
    }

    fun startNewChat() {
        _activeThreadId.value = null
        _streamingText.value = null
        _errorBanner.value = null
    }

    fun deleteThread(threadId: String) {
        viewModelScope.launch {
            if (_activeThreadId.value == threadId) {
                _activeThreadId.value = null
            }
            repository.deleteChatThread(currentUserId, threadId)
        }
    }

    fun sendMessage(userText: String, attachedBitmap: Bitmap?) {
        val cleanText = userText.trim()
        if (cleanText.isBlank() && attachedBitmap == null) return
        if (_isSending.value) return

        val promptToSend = cleanText.ifBlank { "Analyze this image and explain in Hausa and English." }
        viewModelScope.launch {
            _isSending.value = true
            _errorBanner.value = null
            _streamingText.value = ""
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

                repository.appendChatMessage(
                    threadId = threadId,
                    role = "USER",
                    text = promptToSend,
                    imageIncluded = attachedBitmap != null,
                    newTitleIfFirst = if (isFirstTurn) promptToSend.take(48) else null
                ).getOrThrow()

                val replyBuilder = StringBuilder()
                chatAdapter.streamChatReply(
                    history = existingHistory,
                    userMessage = promptToSend,
                    attachedBitmap = attachedBitmap,
                    languageMode = _languageMode.value
                ).collect { delta ->
                    replyBuilder.append(delta)
                    _streamingText.value = replyBuilder.toString()
                }

                val finalReply = replyBuilder.toString().trim()
                if (finalReply.isNotEmpty()) {
                    repository.appendChatMessage(
                        threadId = threadId,
                        role = "MODEL",
                        text = finalReply,
                        imageIncluded = false
                    )
                } else {
                    _errorBanner.value = "Gemini returned an empty response. Please try again."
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
                _isSending.value = false
            }
        }
    }

    fun saveMessageAsProject(prompt: String, reply: String) {
        viewModelScope.launch {
            val res = repository.saveProject(
                title = reply.lineSequence().firstOrNull()?.take(48)?.ifBlank { "Hausa AI Script" } ?: "Hausa AI Script",
                category = ProjectCategory.CHAT,
                prompt = prompt,
                outputSummary = reply,
                provider = chatAdapter.providerName,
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
            userId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ChatViewModel(repository, chatAdapter, userId) }
        }
    }
}
