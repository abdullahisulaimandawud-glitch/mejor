package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.NanoBananaImageAdapter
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

sealed interface BitmapGenUiState {
    data object Idle : BitmapGenUiState
    data object Loading : BitmapGenUiState
    data class Success(val bitmap: Bitmap, val promptUsed: String, val modelLabel: String) : BitmapGenUiState
    data class Error(val message: String) : BitmapGenUiState
}

enum class PhotoEditTool(val title: String, val instructionPrefix: String) {
    REMOVE_BG(
        "Remove Background",
        "Keep the exact person/subject from the original photo with identical face, skin tone, hair, and clothing, and replace the entire background with a clean solid neutral studio backdrop for cutout use."
    ),
    REPLACE_BG(
        "Replace Background",
        "Preserve the exact person/subject, facial identity, pose, and proportions from the original photo, and seamlessly place them into this new background environment with matching lighting:"
    ),
    CHANGE_CLOTHING(
        "Change Outfit",
        "Preserve the exact person's face, facial identity, expression, skin tone, and background, while realistically changing only their outfit to:"
    ),
    ENHANCE_QUALITY(
        "Enhance Studio HD",
        "Restore and enhance this photo to crisp studio portrait quality: improve sharpness, dynamic range, and balanced lighting while strictly preserving the person's natural identity and features."
    ),
    REMOVE_OBJECT(
        "Remove Object",
        "Preserve the main subject and overall scene faithfully, while cleanly removing the specified unwanted object and naturally reconstructing the area behind it:"
    ),
    PORTRAIT_RETOUCH(
        "Portrait Polish",
        "Apply subtle editorial portrait lighting and natural skin-tone refinement while preserving the person's exact facial identity, expression, and cultural attire."
    )
}

class ImageAndPhotoViewModel(
    private val repository: StudioRepository,
    private val imageAdapter: NanoBananaImageAdapter
) : ViewModel() {

    private val _imageGenState = MutableStateFlow<BitmapGenUiState>(BitmapGenUiState.Idle)
    val imageGenState: StateFlow<BitmapGenUiState> = _imageGenState.asStateFlow()

    private val _photoEditState = MutableStateFlow<BitmapGenUiState>(BitmapGenUiState.Idle)
    val photoEditState: StateFlow<BitmapGenUiState> = _photoEditState.asStateFlow()

    private val _exportFeedback = MutableStateFlow<String?>(null)
    val exportFeedback: StateFlow<String?> = _exportFeedback.asStateFlow()

    fun generateImage(
        prompt: String,
        stylePreset: String,
        aspectRatio: String,
        referenceBitmap: Bitmap?,
        useProQuality: Boolean
    ) {
        if (prompt.isBlank()) {
            _imageGenState.value = BitmapGenUiState.Error("Please enter a visual prompt first.")
            return
        }
        val composedPrompt = buildString {
            append(prompt.trim())
            if (stylePreset.isNotBlank()) {
                append(". Style direction: ").append(stylePreset)
            }
            if (referenceBitmap != null) {
                append(". Maintain strict character facial consistency and identity from the attached reference photo.")
            }
        }
        val modelLabel = if (useProQuality) "Nano Banana Pro (Gemini 3 Pro Image)" else "Nano Banana 2.1"

        viewModelScope.launch {
            _imageGenState.value = BitmapGenUiState.Loading
            try {
                val bitmap = imageAdapter.generateImage(
                    prompt = composedPrompt,
                    aspectRatio = aspectRatio,
                    referenceBitmap = referenceBitmap,
                    useProQuality = useProQuality
                )
                _imageGenState.value = BitmapGenUiState.Success(bitmap, composedPrompt, modelLabel)
            } catch (e: TimeoutCancellationException) {
                _imageGenState.value = BitmapGenUiState.Error("Image generation timed out after 60s. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ImagePhotoVM", "Image generation failed", e)
                _imageGenState.value = BitmapGenUiState.Error(
                    e.localizedMessage ?: "Image generation failed. Verify Blaze plan/App Check."
                )
            }
        }
    }

    fun editPhoto(
        sourceBitmap: Bitmap?,
        tool: PhotoEditTool,
        customDetails: String
    ) {
        if (sourceBitmap == null) {
            _photoEditState.value = BitmapGenUiState.Error("Please select a photo from your gallery first.")
            return
        }
        val instruction = if (customDetails.isBlank()) {
            tool.instructionPrefix
        } else {
            "${tool.instructionPrefix} ${customDetails.trim()}"
        }

        viewModelScope.launch {
            _photoEditState.value = BitmapGenUiState.Loading
            try {
                val edited = imageAdapter.editPhoto(sourceBitmap, instruction)
                _photoEditState.value = BitmapGenUiState.Success(edited, instruction, "Nano Banana 2.1 Editor")
            } catch (e: TimeoutCancellationException) {
                _photoEditState.value = BitmapGenUiState.Error("Photo edit timed out after 60s. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ImagePhotoVM", "Photo edit failed", e)
                _photoEditState.value = BitmapGenUiState.Error(
                    e.localizedMessage ?: "Photo edit failed. Verify Blaze plan/App Check."
                )
            }
        }
    }

    fun saveAndDownloadImage(
        context: Context,
        bitmap: Bitmap,
        title: String,
        prompt: String,
        providerLabel: String,
        aspectRatio: String,
        category: ProjectCategory
    ) {
        viewModelScope.launch {
            val exportRes = MediaExporter.saveBitmapToDevice(context, bitmap, title)
            exportRes.onSuccess { exported ->
                repository.logDownload(
                    fileName = exported.fileName,
                    mediaType = DownloadMediaType.IMAGE,
                    provider = providerLabel,
                    localUri = exported.uriString,
                    sizeBytes = exported.sizeBytes
                )
                repository.saveProject(
                    title = title.take(100),
                    category = category,
                    prompt = prompt,
                    outputSummary = "Saved image ${exported.fileName}",
                    provider = providerLabel,
                    aspectRatio = aspectRatio,
                    localFileUri = exported.uriString
                )
                _exportFeedback.value = "Saved to Pictures/HausaAIStudio & My Projects"
            }.onFailure { err ->
                _exportFeedback.value = "Save failed: ${err.localizedMessage}"
            }
        }
    }

    fun clearFeedback() {
        _exportFeedback.value = null
    }

    companion object {
        fun provideFactory(
            repository: StudioRepository,
            imageAdapter: NanoBananaImageAdapter
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ImageAndPhotoViewModel(repository, imageAdapter) }
        }
    }
}
