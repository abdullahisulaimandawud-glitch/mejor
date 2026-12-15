package com.example.ui

import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.ProviderConnectionStatus
import com.example.ai.RemoteRenderResult
import com.example.core.MediaExporter
import com.example.ui.theme.AmberNotice
import com.example.ui.theme.BrightViolet
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.DeepPurpleContainer
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.MidnightBlue
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StudioBorder
import com.example.viewmodel.SunoTrackItem
import com.example.viewmodel.UiState
import com.example.viewmodel.VideoAndMusicViewModel
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun MusicStudioScreen(
    viewModel: VideoAndMusicViewModel,
    musicBackendEndpoint: String,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val songState by viewModel.songState.collectAsStateWithLifecycle()
    val sunoTracks by viewModel.sunoTracks.collectAsStateWithLifecycle()
    val selectedTrackId by viewModel.selectedSunoTrackId.collectAsStateWithLifecycle()
    val isDraftingLyrics by viewModel.isDraftingLyrics.collectAsStateWithLifecycle()
    val draftedLyrics by viewModel.draftedLyrics.collectAsStateWithLifecycle()
    val renderResult by viewModel.musicRenderResult.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmittingMusicRender.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    var isCustomMode by remember { mutableStateOf(false) }
    var prompt by remember { mutableStateOf("") }
    var customTitle by remember { mutableStateOf("") }
    var customLyrics by remember { mutableStateOf("") }
    var styleTags by remember { mutableStateOf("Afrobeats, Kalangu Talking Drum, Uplifting") }
    var selectedGenre by remember { mutableStateOf("Traditional Hausa") }
    var selectedMood by remember { mutableStateOf("Uplifting") }
    var selectedLang by remember { mutableStateOf("Hausa") }
    var instrumentalOnly by remember { mutableStateOf(false) }

    LaunchedEffect(draftedLyrics) {
        if (!draftedLyrics.isNullOrBlank()) {
            customLyrics = draftedLyrics.orEmpty()
            viewModel.clearDraftedLyrics()
        }
    }

    // Real MediaPlayer state for WAV playback + waveform scrubbing
    val mediaPlayer = remember { MediaPlayer() }
    var playingTrackId by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(0L) }

    var ttsReady by remember { mutableStateOf(false) }
    var isSpeakingTts by remember { mutableStateOf(false) }
    val tts = remember(context) {
        TextToSpeech(context) { status -> ttsReady = status == TextToSpeech.SUCCESS }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            }
            tts.stop()
            tts.shutdown()
        }
    }

    LaunchedEffect(playingTrackId, isPlaying) {
        while (playingTrackId != null && isPlaying) {
            runCatching {
                if (mediaPlayer.isPlaying) {
                    currentPosMs = mediaPlayer.currentPosition.toLong()
                    totalDurationMs = mediaPlayer.duration.toLong().coerceAtLeast(1L)
                }
            }
            delay(200L)
        }
    }

    fun playOrToggleTrack(track: SunoTrackItem) {
        val file = track.wavFile ?: return
        viewModel.selectSunoTrack(track.id)
        if (playingTrackId == track.id) {
            runCatching {
                if (mediaPlayer.isPlaying) {
                    mediaPlayer.pause()
                    isPlaying = false
                } else {
                    mediaPlayer.start()
                    isPlaying = true
                }
            }
            return
        }
        runCatching {
            mediaPlayer.reset()
            mediaPlayer.setDataSource(file.absolutePath)
            mediaPlayer.prepare()
            mediaPlayer.setOnCompletionListener {
                isPlaying = false
                currentPosMs = 0L
            }
            totalDurationMs = mediaPlayer.duration.toLong().coerceAtLeast(track.durationMs)
            currentPosMs = 0L
            playingTrackId = track.id
            mediaPlayer.start()
            isPlaying = true
        }
    }

    val activeTrack = sunoTracks.firstOrNull { it.id == selectedTrackId } ?: sunoTracks.firstOrNull()

    val genres = listOf("Traditional Hausa", "Afrobeats", "Hausa Hip-Hop", "R&B", "Gospel", "Amapiano Fusion")
    val moods = listOf("Uplifting", "Romantic", "Epic Royal", "Chill Groove", "Celebration")
    val stylePresets = listOf(
        "Kalangu Talking Drum",
        "Afrobeats Groove",
        "Amapiano Log Drum",
        "Hausa Hip-Hop",
        "Gospel Choir",
        "Warm Acoustic",
        "808 Trap"
    )
    val sectionTags = listOf("[Intro]", "[Verse 1]", "[Chorus]", "[Verse 2]", "[Bridge]", "[Outro]")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, CyberBlue.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_music_studio_banner,
                    contentDescription = "Suno-Style AI Music Studio",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(listOf(ObsidianBlack.copy(alpha = 0.25f), MidnightBlue.copy(alpha = 0.92f)))
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("AI Music Studio", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Surface(color = CyberBlue.copy(alpha = 0.2f), shape = RoundedCornerShape(999.dp)) {
                            Text(
                                "Suno Mode • 2x WAV",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberBlue,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        "Simple & Custom Lyrics • Multi-Track Synth WAV (v1 & v2) • Album Cover + Lyria",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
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
                        Text(feedback.orEmpty(), style = MaterialTheme.typography.bodySmall, color = Color.White, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.clearFeedback() }) { Text("OK") }
                    }
                }
            }
        }

        // Creator Card (Simple Mode / Custom Mode like Suno AI)
        item {
            StudioGlassCard(glowAccent = CyberBlue) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isCustomMode,
                        onClick = { isCustomMode = false },
                        label = { Text("Simple Mode") },
                        leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberBlue.copy(alpha = 0.25f),
                            selectedLabelColor = Color.White,
                            containerColor = MidnightBlue,
                            labelColor = MutedSlate
                        ),
                        modifier = Modifier.weight(1f).testTag("music_simple_mode_tab")
                    )
                    FilterChip(
                        selected = isCustomMode,
                        onClick = { isCustomMode = true },
                        label = { Text("Custom Mode") },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricPurple.copy(alpha = 0.28f),
                            selectedLabelColor = Color.White,
                            containerColor = MidnightBlue,
                            labelColor = MutedSlate
                        ),
                        modifier = Modifier.weight(1f).testTag("music_custom_mode_tab")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!isCustomMode) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Song Description") },
                        placeholder = { Text("e.g., A joyful Kano wedding song mixing kalangu talking drums with warm Afrobeats guitars") },
                        minLines = 3,
                        maxLines = 5,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberBlue,
                            unfocusedBorderColor = StudioBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = CyberBlue,
                            unfocusedLabelColor = MutedSlate
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("music_prompt_input")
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

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Mood", style = MaterialTheme.typography.labelLarge, color = BrightViolet)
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
                } else {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("Song Title") },
                        placeholder = { Text("e.g., Hasken Kano") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberBlue,
                            unfocusedBorderColor = StudioBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = CyberBlue,
                            unfocusedLabelColor = MutedSlate
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("music_custom_title_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = styleTags,
                        onValueChange = { styleTags = it },
                        label = { Text("Style of Music (comma separated)") },
                        placeholder = { Text("Afrobeats, Kalangu, Male Vocal, 108 BPM") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberBlue,
                            unfocusedBorderColor = StudioBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedLabelColor = CyberBlue,
                            unfocusedLabelColor = MutedSlate
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("music_style_tags_input")
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        stylePresets.forEach { tag ->
                            val selected = styleTags.contains(tag, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    styleTags = if (selected) {
                                        styleTags.split(",").map { it.trim() }.filter { !it.equals(tag, ignoreCase = true) && it.isNotEmpty() }.joinToString(", ")
                                    } else {
                                        if (styleTags.isBlank()) tag else "$styleTags, $tag"
                                    }
                                },
                                label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricPurple.copy(alpha = 0.28f),
                                    selectedLabelColor = Color.White,
                                    containerColor = MidnightBlue,
                                    labelColor = MutedSlate
                                )
                            )
                        }
                    }

                    if (!instrumentalOnly) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Custom Lyrics", style = MaterialTheme.typography.labelLarge, color = BrightViolet)
                            TextButton(
                                onClick = {
                                    val topic = customTitle.ifBlank { prompt.ifBlank { styleTags } }
                                    viewModel.draftCustomLyrics(topic, styleTags, selectedLang)
                                },
                                enabled = !isDraftingLyrics,
                                modifier = Modifier.testTag("ai_write_lyrics_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isDraftingLyrics) "Writing..." else "AI Write Lyrics")
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            sectionTags.forEach { tag ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        customLyrics = if (customLyrics.isBlank()) "$tag\n" else "${customLyrics.trimEnd()}\n\n$tag\n"
                                    },
                                    label = { Text(tag, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = customLyrics,
                            onValueChange = { customLyrics = it },
                            placeholder = { Text("[Verse 1]\nWrite your own Hausa/English lyrics or tap 'AI Write Lyrics'...") },
                            minLines = 4,
                            maxLines = 8,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricPurple,
                                unfocusedBorderColor = StudioBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("music_custom_lyrics_input")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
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

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Instrumental Only", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Switch(checked = instrumentalOnly, onCheckedChange = { instrumentalOnly = it })
                }

                Spacer(modifier = Modifier.height(10.dp))
                GlowingPrimaryButton(
                    text = if (songState is UiState.Loading) "Creating 2 Song Variations..." else "Create Song (v1 & v2 Audio + Art)",
                    icon = Icons.Filled.MusicNote,
                    isLoading = songState is UiState.Loading,
                    onClick = {
                        viewModel.createSunoTracks(
                            context = context,
                            isCustomMode = isCustomMode,
                            prompt = prompt,
                            customLyrics = customLyrics,
                            customTitle = customTitle,
                            styleTags = styleTags,
                            genre = selectedGenre,
                            mood = selectedMood,
                            language = selectedLang,
                            instrumentalOnly = instrumentalOnly
                        )
                    },
                    modifier = Modifier.testTag("compose_song_button")
                )
            }
        }

        if (songState is UiState.Loading) {
            item {
                StudioGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = CyberBlue, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            "Composing lyrics, synthesizing v1 & v2 WAV audio tracks, and painting cover art...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                    }
                }
            }
        } else if (songState is UiState.Error) {
            item { ErrorNoticeCard((songState as UiState.Error).message) }
        }

        // Active Suno Track Player & Waveform Scrubber
        if (activeTrack != null) {
            item {
                val isTrackPlaying = playingTrackId == activeTrack.id && isPlaying
                val effectiveTotal = if (playingTrackId == activeTrack.id && totalDurationMs > 0L) totalDurationMs else activeTrack.durationMs.coerceAtLeast(1L)
                val progress = if (playingTrackId == activeTrack.id) (currentPosMs.toFloat() / effectiveTotal.toFloat()).coerceIn(0f, 1f) else 0f

                StudioGlassCard(glowAccent = ElectricPurple) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(ElectricPurple, CyberBlue)))
                        ) {
                            if (activeTrack.coverBitmap != null) {
                                Image(
                                    bitmap = activeTrack.coverBitmap.asImageBitmap(),
                                    contentDescription = activeTrack.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    Icons.Filled.LibraryMusic,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.align(Alignment.Center).size(30.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(activeTrack.title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${activeTrack.variationLabel} • ${activeTrack.song.bpm} BPM • ${activeTrack.song.musicalKey}",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyberBlue
                            )
                            Text(
                                activeTrack.styleTags,
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        FilledIconButton(
                            onClick = { playOrToggleTrack(activeTrack) },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = CyberBlue, contentColor = ObsidianBlack),
                            modifier = Modifier.size(48.dp).testTag("music_active_play_button")
                        ) {
                            Icon(
                                if (isTrackPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isTrackPlaying) "Pause" else "Play"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    // 48-Bar Interactive Waveform Visualizer
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        val bars = activeTrack.waveform
                        if (bars.isNotEmpty()) {
                            val barWidth = (size.width / bars.size) * 0.65f
                            val step = size.width / bars.size
                            bars.forEachIndexed { idx, amp ->
                                val barFraction = idx.toFloat() / bars.size.toFloat()
                                val barHeight = (size.height * amp).coerceAtLeast(6f)
                                val top = (size.height - barHeight) / 2f
                                val color = if (barFraction <= progress) CyberBlue else StudioBorder
                                drawRoundRect(
                                    color = color,
                                    topLeft = Offset(idx * step, top),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                            }
                        }
                    }

                    Slider(
                        value = progress,
                        onValueChange = { frac ->
                            if (playingTrackId != activeTrack.id) {
                                playOrToggleTrack(activeTrack)
                            }
                            val seekMs = (frac * effectiveTotal).toInt()
                            runCatching {
                                mediaPlayer.seekTo(seekMs)
                                currentPosMs = seekMs.toLong()
                            }
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = CyberBlue,
                            activeTrackColor = CyberBlue,
                            inactiveTrackColor = StudioBorder
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatDurationMs(if (playingTrackId == activeTrack.id) currentPosMs else 0L), style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                        Text("Chords: ${activeTrack.song.chordProgression.joinToString(" - ")}", style = MaterialTheme.typography.labelSmall, color = BrightViolet)
                        Text(formatDurationMs(effectiveTotal), style = MaterialTheme.typography.labelSmall, color = MutedSlate)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { viewModel.exportSunoWav(context, activeTrack) },
                            modifier = Modifier.weight(1f).testTag("export_wav_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save WAV")
                        }
                        OutlinedButton(
                            onClick = {
                                activeTrack.wavFile?.let { file ->
                                    MediaExporter.shareAudioFile(context, file, activeTrack.title)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share Audio")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (isSpeakingTts) {
                                    tts.stop()
                                    isSpeakingTts = false
                                } else if (ttsReady) {
                                    val locale = if (selectedLang == "Hausa") Locale("ha", "NG") else Locale("en", "NG")
                                    val res = tts.setLanguage(locale)
                                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                                        tts.language = Locale.US
                                    }
                                    isSpeakingTts = true
                                    tts.speak(activeTrack.song.lyrics.take(1500), TextToSpeech.QUEUE_FLUSH, null, "suno_tts")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(if (isSpeakingTts) Icons.Filled.Stop else Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isSpeakingTts) "Stop Vocal" else "Vocal Readout")
                        }
                        OutlinedButton(
                            onClick = { viewModel.exportSongLyrics(context, activeTrack.song, activeTrack.prompt) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Lyrics TXT")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    val lyricLines = remember(activeTrack.id) {
                        activeTrack.song.lyrics.lines().filter { it.isNotBlank() }
                    }
                    val activeLineIdx = if (isTrackPlaying && lyricLines.isNotEmpty()) {
                        (progress * lyricLines.size).toInt().coerceIn(0, lyricLines.lastIndex)
                    } else -1

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianBlack.copy(alpha = 0.7f))
                            .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Lyrics & Sections", style = MaterialTheme.typography.labelLarge, color = CyberBlue)
                        lyricLines.forEachIndexed { idx, line ->
                            val isSection = line.trim().startsWith("[")
                            val highlighted = idx == activeLineIdx
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (isSection || highlighted) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = when {
                                    highlighted -> CyberBlue
                                    isSection -> BrightViolet
                                    else -> Color.White
                                }
                            )
                        }
                    }
                }
            }
        }

        // Generated Song Queue (v1 & v2 Variation Cards)
        if (sunoTracks.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = CyberBlue)
                    Text("Generated Tracks (${sunoTracks.size})", style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
            }
            items(sunoTracks, key = { it.id }) { track ->
                val isSelected = activeTrack?.id == track.id
                val isThisPlaying = playingTrackId == track.id && isPlaying
                StudioGlassCard(glowAccent = if (isSelected) CyberBlue else StudioBorder) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectSunoTrack(track.id) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(listOf(ElectricPurple, CyberBlue)))
                        ) {
                            if (track.coverBitmap != null) {
                                Image(
                                    bitmap = track.coverBitmap.asImageBitmap(),
                                    contentDescription = track.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.align(Alignment.Center))
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${track.variationLabel} • ${formatDurationMs(track.durationMs)}", style = MaterialTheme.typography.labelSmall, color = CyberBlue)
                            Text(track.styleTags, style = MaterialTheme.typography.bodySmall, color = MutedSlate, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        FilledIconButton(
                            onClick = { playOrToggleTrack(track) },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (isThisPlaying) CyberBlue else MidnightBlue,
                                contentColor = if (isThisPlaying) ObsidianBlack else Color.White
                            ),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(if (isThisPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "Play/Pause")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                isCustomMode = true
                                customTitle = "${track.song.title} Remix"
                                styleTags = track.styleTags
                                customLyrics = track.song.lyrics
                            }
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Remix / Extend")
                        }
                        TextButton(onClick = { viewModel.saveSunoTrackProject(track) }) {
                            Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save Project")
                        }
                    }
                }
            }
        }

        // Google Lyria Cloud Audio Engine
        item {
            val connected = musicBackendEndpoint.isNotBlank()
            StudioGlassCard(glowAccent = if (connected) CyberBlue else AmberNotice) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Google Lyria Cloud Audio Engine", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    ProviderStatusPill(
                        if (connected) ProviderConnectionStatus.CONNECTED
                        else ProviderConnectionStatus.BACKEND_REQUIRED
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (connected) {
                        "Connected to cloud vocal/audio render endpoint: $musicBackendEndpoint"
                    } else {
                        "Above WAV tracks synthesize instantly on-device via Studio Synth. Configure a Vertex AI Lyria server proxy URL in Settings for cloud vocal singing synthesis."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val activePrompt = activeTrack?.let { "${it.song.title} (${it.styleTags}): ${it.song.productionNotes}" } ?: prompt
                            viewModel.submitExternalMusicRender(
                                endpointUrl = musicBackendEndpoint,
                                prompt = activePrompt,
                                genre = selectedGenre,
                                mood = selectedMood,
                                instrumentalOnly = instrumentalOnly
                            )
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSubmitting) "Submitting..." else "Render with Lyria")
                    }
                    if (!connected) {
                        OutlinedButton(onClick = onOpenSettings) {
                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Setup")
                        }
                    }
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
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
