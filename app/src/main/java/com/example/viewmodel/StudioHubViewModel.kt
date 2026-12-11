package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.KlingVideoAdapter
import com.example.ai.LyriaMusicAdapter
import com.example.ai.ProviderConnectionStatus
import com.example.ai.ProviderStatusCard
import com.example.ai.RunwayVideoAdapter
import com.example.ai.VeoVideoAdapter
import com.example.core.SettingsStore
import com.example.core.StudioSettings
import com.example.data.CreativeProject
import com.example.data.DownloadRecord
import com.example.data.LanguageMode
import com.example.data.StudioRepository
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class StudioHubViewModel(
    private val repository: StudioRepository,
    private val settingsStore: SettingsStore,
    private val currentUserId: String
) : ViewModel() {

    private val veoAdapter = VeoVideoAdapter()
    private val klingAdapter = KlingVideoAdapter()
    private val runwayAdapter = RunwayVideoAdapter()
    private val lyriaAdapter = LyriaMusicAdapter()

    val settings: StateFlow<StudioSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StudioSettings())

    val providerStatuses: StateFlow<List<ProviderStatusCard>> = settings
        .map { cfg ->
            listOf(
                ProviderStatusCard(
                    id = "gemini",
                    name = "Gemini 4 Hydrogen",
                    capability = "Hausa/English AI Chat, Storyboards & Scripts",
                    status = ProviderConnectionStatus.CONNECTED,
                    detail = "Live via Firebase AI Logic + App Check",
                    setupRequirement = "Ready to use"
                ),
                ProviderStatusCard(
                    id = "nano_banana",
                    name = "Nano Banana 2.1",
                    capability = "AI Image Generation & Photo Editing",
                    status = ProviderConnectionStatus.CONNECTED,
                    detail = "Live via Firebase AI Logic (requires Blaze plan quota)",
                    setupRequirement = "If quota errors appear, enable Blaze billing on the Firebase project"
                ),
                veoAdapter.getStatus(cfg.videoBackendEndpoint),
                klingAdapter.getStatus(cfg.videoBackendEndpoint),
                runwayAdapter.getStatus(cfg.videoBackendEndpoint),
                lyriaAdapter.getStatus(cfg.musicBackendEndpoint)
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreError(error, "Failed to load profile")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val projects: StateFlow<UiState<List<CreativeProject>>> = repository.observeProjects(currentUserId)
        .map<List<CreativeProject>, UiState<List<CreativeProject>>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreError(error, "Failed to load projects")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val downloads: StateFlow<UiState<List<DownloadRecord>>> = repository.observeDownloads(currentUserId)
        .map<List<DownloadRecord>, UiState<List<DownloadRecord>>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreError(error, "Failed to load downloads")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private fun unwrapFirestoreError(error: Throwable, fallback: String): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w("StudioHubVM", fallback, root)
        return root.localizedMessage ?: fallback
    }

    fun syncUserProfile(displayName: String, email: String?, photoUrl: String?) {
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayName = displayName,
                email = email,
                photoUrl = photoUrl,
                preferredLanguage = settings.value.preferredLanguage
            )
        }
    }

    fun setPreferredLanguage(mode: LanguageMode) {
        viewModelScope.launch {
            settingsStore.setPreferredLanguage(mode)
            val res = repository.updatePreferredLanguage(currentUserId, mode)
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to sync language"
            }
        }
    }

    fun setAutoSpeakReplies(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoSpeakReplies(enabled) }
    }

    fun setDefaultAspectRatio(ratio: String) {
        viewModelScope.launch { settingsStore.setDefaultAspectRatio(ratio) }
    }

    fun saveBackendEndpoints(videoUrl: String, musicUrl: String) {
        viewModelScope.launch {
            settingsStore.setVideoBackendEndpoint(videoUrl)
            settingsStore.setMusicBackendEndpoint(musicUrl)
            _actionMessage.value = "Provider endpoints saved."
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val res = repository.deleteProject(currentUserId, projectId)
            _actionMessage.value = if (res.isSuccess) "Project removed" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteDownload(downloadId: String) {
        viewModelScope.launch {
            val res = repository.deleteDownloadRecord(currentUserId, downloadId)
            _actionMessage.value = if (res.isSuccess) "Download record removed" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    companion object {
        fun provideFactory(
            repository: StudioRepository,
            settingsStore: SettingsStore,
            userId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                StudioHubViewModel(repository, settingsStore, userId)
            }
        }
    }
}
