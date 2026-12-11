package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.LanguageMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "hausa_ai_studio_prefs")

data class StudioSettings(
    val preferredLanguage: LanguageMode = LanguageMode.BILINGUAL,
    val autoSpeakReplies: Boolean = false,
    val defaultAspectRatio: String = "9:16",
    val videoBackendEndpoint: String = "",
    val musicBackendEndpoint: String = ""
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val AUTO_SPEAK_REPLIES = booleanPreferencesKey("auto_speak_replies")
        val DEFAULT_ASPECT_RATIO = stringPreferencesKey("default_aspect_ratio")
        val VIDEO_BACKEND_ENDPOINT = stringPreferencesKey("video_backend_endpoint")
        val MUSIC_BACKEND_ENDPOINT = stringPreferencesKey("music_backend_endpoint")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        val lang = LanguageMode.fromRaw(prefs[Keys.PREFERRED_LANGUAGE])
        StudioSettings(
            preferredLanguage = lang,
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK_REPLIES] ?: false,
            defaultAspectRatio = prefs[Keys.DEFAULT_ASPECT_RATIO] ?: "9:16",
            videoBackendEndpoint = prefs[Keys.VIDEO_BACKEND_ENDPOINT].orEmpty(),
            musicBackendEndpoint = prefs[Keys.MUSIC_BACKEND_ENDPOINT].orEmpty()
        )
    }

    suspend fun setPreferredLanguage(languageMode: LanguageMode) {
        context.studioDataStore.edit { it[Keys.PREFERRED_LANGUAGE] = languageMode.name }
    }

    suspend fun setAutoSpeakReplies(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTO_SPEAK_REPLIES] = enabled }
    }

    suspend fun setDefaultAspectRatio(ratio: String) {
        context.studioDataStore.edit { it[Keys.DEFAULT_ASPECT_RATIO] = ratio }
    }

    suspend fun setVideoBackendEndpoint(url: String) {
        context.studioDataStore.edit { it[Keys.VIDEO_BACKEND_ENDPOINT] = url.trim() }
    }

    suspend fun setMusicBackendEndpoint(url: String) {
        context.studioDataStore.edit { it[Keys.MUSIC_BACKEND_ENDPOINT] = url.trim() }
    }
}
