package com.example.ui

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.ProviderConnectionStatus
import com.example.ai.RemoteRenderResult
import com.example.ui.theme.AmberNotice
import com.example.ui.theme.BrightViolet
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.DeepPurpleContainer
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.MidnightBlue
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StudioBorder
import com.example.viewmodel.UiState
import com.example.viewmodel.VideoAndMusicViewModel
import java.util.Locale

@Composable
fun MusicStudioScreen(
    viewModel: VideoAndMusicViewModel,
    musicBackendEndpoint: String,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val songState by viewModel.songState.collectAsStateWithLifecycle()
    val renderResult by viewModel.musicRenderResult.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmittingMusicRender.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf("Traditional Hausa") }
    var selectedMood by remember { mutableStateOf("Uplifting") }
    var selectedLang by remember { mutableStateOf("Hausa") }
    var instrumentalOnly by remember { mutableStateOf(false) }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        TextToSpeech(context) { status -> ttsReady = status == TextToSpeech.SUCCESS }
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val genres = listOf("Traditional Hausa", "Afrobeats", "Hausa Hip-Hop", "R&B", "Gospel", "Amapiano Fusion")
    val moods = listOf("Uplifting", "Romantic", "Epic Royal", "Chill Groove", "Celebration")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, CyberBlue.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_music_studio_banner),
                    contentDescription = "AI Music Studio",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(listOf(ObsidianBlack.copy(alpha = 0.25f), MidnightBlue.copy(alpha = 0.9f)))
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text("AI Music Studio", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text(
                        "Hausa, Afrobeats, Gospel & Traditional Composition + Google Lyria Adapter",
                        style = MaterialTheme.typography.bodySmall,
                        color = CyberBlue
                    )
                }
            }
        }

        if (feedback != null) {
            item {
                Surface(color = DeepPurpleContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(feedback.orEmpty(), style = MaterialTheme.typography.bodySmall, color = Color.White)
                        TextButton(onClick = { viewModel.clearFeedback() }) { Text("OK") }
                    }
                }
            }
        }

        item {
            val connected = musicBackendEndpoint.isNotBlank()
            StudioGlassCard(glowAccent = if (connected) CyberBlue else AmberNotice) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Google Lyria Audio Engine", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    ProviderStatusPill(
                        if (connected) ProviderConnectionStatus.CONNECTED
                        else ProviderConnectionStatus.BACKEND_REQUIRED
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (connected) {
                        "Connected to audio render endpoint: $musicBackendEndpoint"
                    } else {
                        "Full WAV/MP3 audio synthesis requires a Vertex AI Lyria server proxy URL in Settings. Live Hausa/English songwriting, BPM, key & instrumentation run directly via Gemini below."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
                if (!connected) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Configure Lyria Endpoint")
                    }
                }
            }
        }

        item {
            StudioGlassCard(glowAccent = CyberBlue) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Song Theme / Beat Prompt") },
                    placeholder = { Text("e.g., A celebratory Hausa wedding song blending kalangu talking drums with modern Afrobeats") },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberBlue,
                        unfocusedBorderColor = StudioBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = CyberBlue,
                        unfocusedLabelColor = MutedSlate
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("music_prompt_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text("Genre", style = MaterialTheme.typography.labelLarge, color = BrightViolet)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    genres.forEach { g ->
                        FilterChip(
                            selected = selectedGenre == g,
                            onClick = { selectedGenre = g },
                            label = { Text(g) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricPurple.copy(alpha = 0.28f),
                                selectedLabelColor = Color.White,
                                containerColor = MidnightBlue,
                                labelColor = MutedSlate
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Mood & Language", style = MaterialTheme.typography.labelLarge, color = BrightViolet)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    moods.forEach { m ->
                        FilterChip(
                            selected = selectedMood == m,
                            onClick = { selectedMood = m },
                            label = { Text(m) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberBlue.copy(alpha = 0.25f),
                                selectedLabelColor = Color.White,
                                containerColor = MidnightBlue,
                                labelColor = MutedSlate
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Hausa", "English", "Hausa + English").forEach { lang ->
                        FilterChip(
                            selected = selectedLang == lang,
                            onClick = { selectedLang = lang },
                            label = { Text(lang) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricPurple.copy(alpha = 0.28f),
                                selectedLabelColor = Color.White,
                                containerColor = MidnightBlue,
                                labelColor = MutedSlate
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Instrumental Arrangement Only", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Switch(checked = instrumentalOnly, onCheckedChange = { instrumentalOnly = it })
                }

                Spacer(modifier = Modifier.height(12.dp))
                GlowingPrimaryButton(
                    text = if (songState is UiState.Loading) "Composing Song..." else "Compose Song & Arrangement",
                    icon = Icons.Filled.MusicNote,
                    isLoading = songState is UiState.Loading,
                    onClick = {
                        viewModel.composeSong(prompt, selectedGenre, selectedMood, selectedLang, instrumentalOnly)
                    },
                    modifier = Modifier.testTag("compose_song_button")
                )

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        viewModel.submitExternalMusicRender(
                            endpointUrl = musicBackendEndpoint,
                            prompt = prompt,
                            genre = selectedGenre,
                            mood = selectedMood,
                            instrumentalOnly = instrumentalOnly
                        )
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isSubmitting) "Submitting to Lyria..." else "Synthesize Audio via Google Lyria")
                }
            }
        }

        if (renderResult != null) {
            item {
                when (val res = renderResult!!) {
                    is RemoteRenderResult.Success -> StudioGlassCard(glowAccent = CyberBlue) {
                        Text("Lyria Audio Track Ready", style = MaterialTheme.typography.titleSmall, color = CyberBlue)
                        Text("Audio URL: ${res.mediaUrl}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                    }
                    is RemoteRenderResult.Unavailable -> StudioGlassCard(glowAccent = AmberNotice) {
                        Text("${res.providerName}: ${res.reason}", style = MaterialTheme.typography.titleSmall, color = AmberNotice)
                        Text(res.setupGuide, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    }
                    is RemoteRenderResult.Failed -> ErrorNoticeCard(res.message)
                }
            }
        }

        when (val sState = songState) {
            is UiState.Loading -> item {
                StudioGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = CyberBlue, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Writing Hausa/English lyrics, tempo & instrumentation...", color = Color.White)
                    }
                }
            }
            is UiState.Error -> item { ErrorNoticeCard(sState.message) }
            is UiState.Success -> {
                val song = sState.data
                if (song != null) {
                    item {
                        StudioGlassCard(glowAccent = ElectricPurple) {
                            Text(song.title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Text(
                                "${song.genre} • ${song.mood} • ${song.bpm} BPM • ${song.musicalKey}",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyberBlue
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Instruments: ${song.instruments.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = BrightViolet
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(song.lyrics, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Production Notes: ${song.productionNotes}", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        if (ttsReady) {
                                            val locale = if (selectedLang == "Hausa") Locale("ha", "NG") else Locale("en", "NG")
                                            val res = tts.setLanguage(locale)
                                            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                                                tts.language = Locale.US
                                            }
                                            tts.speak(song.lyrics.take(1500), TextToSpeech.QUEUE_FLUSH, null, "song_preview")
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Speak Lyrics")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.exportSongLyrics(context, song, prompt) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Download")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
