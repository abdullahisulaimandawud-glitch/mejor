package com.example.ui

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ProviderConnectionStatus
import com.example.ui.theme.AmberNotice
import com.example.ui.theme.BrightViolet
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.StudioBorder
import com.example.viewmodel.UiState
import com.example.viewmodel.VideoAndMusicViewModel

@Composable
fun VideoEditorScreen(
    viewModel: VideoAndMusicViewModel,
    videoBackendEndpoint: String
) {
    val editPlanState by viewModel.videoEditPlanState.collectAsStateWithLifecycle()
    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var clipDescription by remember { mutableStateOf("") }
    var targetMood by remember { mutableStateOf("Cinematic Kannywood Drama") }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) selectedVideoUri = uri
    }

    val backendConnected = videoBackendEndpoint.isNotBlank()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("AI Video Editor", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(
                "Local clip preview, live Gemini Hausa/English subtitles & transparent server processing status",
                style = MaterialTheme.typography.bodySmall,
                color = CyberBlue
            )
        }

        // Video Picker & Real Preview
        item {
            StudioGlassCard(glowAccent = ElectricPurple) {
                OutlinedButton(
                    onClick = {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_editor_pick_button")
                ) {
                    Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (selectedVideoUri == null) "Select Video from Device" else "Change Video Clip")
                }

                if (selectedVideoUri != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                            }
                        },
                        update = { videoView ->
                            if (videoView.tag != selectedVideoUri.toString()) {
                                videoView.tag = selectedVideoUri.toString()
                                videoView.setVideoURI(selectedVideoUri)
                                videoView.start()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                    )
                }
            }
        }

        // Connected AI Tool: Bilingual Subtitles & Sound Cue Generator
        item {
            StudioGlassCard(glowAccent = CyberBlue) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bilingual Subtitles & Sound Cues", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    ProviderStatusPill(ProviderConnectionStatus.CONNECTED)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = clipDescription,
                    onValueChange = { clipDescription = it },
                    label = { Text("Describe dialogue or action in your clip") },
                    placeholder = { Text("e.g., Hero enters Kano marketplace speaking Hausa and greets elders") },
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
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = targetMood,
                    onValueChange = { targetMood = it },
                    label = { Text("Color Grade & Audio Mood") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberBlue,
                        unfocusedBorderColor = StudioBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = CyberBlue,
                        unfocusedLabelColor = MutedSlate
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                GlowingPrimaryButton(
                    text = if (editPlanState is UiState.Loading) "Generating Subtitles..." else "Generate Hausa/English Subtitles & Cues",
                    icon = Icons.Filled.Subtitles,
                    isLoading = editPlanState is UiState.Loading,
                    onClick = { viewModel.generateVideoEditPlan(clipDescription, targetMood) }
                )
            }
        }

        when (val eState = editPlanState) {
            is UiState.Loading -> item {
                StudioGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = CyberBlue, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Generating bilingual subtitles and sound design cues...", color = Color.White)
                    }
                }
            }
            is UiState.Error -> item { ErrorNoticeCard(eState.message) }
            is UiState.Success -> {
                val plan = eState.data
                if (plan != null) {
                    item {
                        StudioGlassCard(glowAccent = ElectricPurple) {
                            Text("Editorial Plan", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(plan.summary, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Color Grade LUT: ${plan.colorGradeNotes}", style = MaterialTheme.typography.bodySmall, color = BrightViolet)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Timecoded Bilingual Subtitles", style = MaterialTheme.typography.labelLarge, color = CyberBlue)
                            plan.subtitles.forEach { sub ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("[${sub.timecode}] HA: ${sub.hausaText}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                                Text("EN: ${sub.englishText}", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("SFX & Music Cues", style = MaterialTheme.typography.labelLarge, color = CyberBlue)
                            plan.soundDesignCues.forEach { cue ->
                                Text("• $cue", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Honest Server-Side Video Processing Capability Matrix
        item {
            StudioGlassCard(glowAccent = if (backendConnected) CyberBlue else AmberNotice) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Server-Side Video Processing", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    ProviderStatusPill(
                        if (backendConnected) ProviderConnectionStatus.CONNECTED
                        else ProviderConnectionStatus.BACKEND_REQUIRED
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tools such as AI Video Background Removal, Multi-Clip Trim/Merge Export, and 4K Video Upscale require a connected FFmpeg / Runway / Veo cloud processing server. They are intentionally disabled here until a video backend endpoint is connected in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }
        }
    }
}
