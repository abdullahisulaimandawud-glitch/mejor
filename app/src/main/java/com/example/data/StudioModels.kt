package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LanguageMode(val displayLabel: String, val hausaLabel: String) {
    HAUSA("Hausa", "Hausa Zalla"),
    ENGLISH("English", "Turanci"),
    BILINGUAL("Hausa + English", "Hausa da Turanci");

    companion object {
        fun fromRaw(raw: String?): LanguageMode =
            entries.firstOrNull { it.name == raw } ?: BILINGUAL
    }
}

enum class ProjectCategory(val label: String) {
    CHAT("AI Chat"),
    VIDEO_SCRIPT("Video Studio"),
    IMAGE("Image Studio"),
    PHOTO_EDIT("Photo Editor"),
    MUSIC("Music Studio");

    companion object {
        fun fromRaw(raw: String?): ProjectCategory =
            entries.firstOrNull { it.name == raw } ?: CHAT
    }
}

enum class DownloadMediaType(val label: String) {
    IMAGE("Image"),
    SCRIPT("Script"),
    LYRICS("Lyrics"),
    VIDEO_SPEC("Video Spec");

    companion object {
        fun fromRaw(raw: String?): DownloadMediaType =
            entries.firstOrNull { it.name == raw } ?: SCRIPT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val preferredLanguage: String = LanguageMode.BILINGUAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CreativeProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = ProjectCategory.CHAT.name,
    val prompt: String = "",
    val outputSummary: String = "",
    val provider: String = "",
    val aspectRatio: String? = null,
    val language: String? = null,
    val localFileUri: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val languageMode: String = LanguageMode.BILINGUAL.name,
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "USER",
    val text: String = "",
    val imageIncluded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DownloadRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fileName: String = "",
    val mediaType: String = DownloadMediaType.IMAGE.name,
    val provider: String = "",
    val localUri: String = "",
    val sizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)
