package com.example.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.viewmodel.BitmapGenUiState
import com.example.viewmodel.UiState
import com.example.viewmodel.VideoAndMusicViewModel
import kotlinx.coroutines.launch

@Composable
fun VideoStudioScreen(
    viewModel: VideoAndMusicViewModel,
    defaultAspectRatio: String,
    videoBackendEndpoint: String,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val planState by viewModel.videoPlanState.collectAsStateWithLifecycle()
    val keyframeState by viewModel.keyframeBitmap.collectAsStateWithLifecycle()
    val renderResult by viewModel.videoRenderResult.collectAsStateWithLifecycle()
    val isSubmittingRender by viewModel.isSubmittingVideoRender.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf("Text-to-Video") }
    var selectedAspect by remember(defaultAspectRatio) { mutableStateOf(defaultAspectRatio) }
    var selectedEnvironment by remember { mutableStateOf("Kano Palace & Heritage") }
    var selectedLanguage by remember { mutableStateOf("Hausa + English") }
    var selectedProvider by remember { mutableStateOf("veo") }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                referenceBitmap = MediaExporter.decodeBitmapFromUri(context, uri, 1024)
            }
        }
    }

    val modes = listOf("Text-to-Video", "Image-to-Video", "Video-to-Video")
    val aspects = listOf("9:16", "16:9", "1:1")
    val environments = listOf(
        "Kano Palace & Heritage",
        "Kannywood Modern Drama",
        "Sahel Golden Hour",
        "Abuja Cyber Skyline",
        "Zaria Traditional Market"
    )
    val providers = listOf("veo" to "Google Veo", "kling" to "Kling AI", "runway" to "Runway Gen-4")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, ElectricPurple.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_video_studio_banner),
                    contentDescription = "AI Video Studio",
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
                    Text("AI Video Studio", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text(
                        "Gemini Storyboard Director + Nano Banana Keyframes + Veo/Kling/Runway Adapters",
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

        // Video Provider Connection Card (Honest status!)
        item {
            val isBackendConnected = videoBackendEndpoint.isNotBlank()
            StudioGlassCard(glowAccent = if (isBackendConnected) CyberBlue else AmberNotice) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Video Render Adapters", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    ProviderStatusPill(
                        if (isBackendConnected) ProviderConnectionStatus.CONNECTED
                        else ProviderConnectionStatus.BACKEND_REQUIRED
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isBackendConnected) {
                        "Connected to render proxy: $videoBackendEndpoint"
                    } else {
                        "Veo, Kling AI, and Runway Gen-4 require a server-side proxy endpoint with billing/API keys. Below, Gemini AI Director & Nano Banana Keyframes are 100% live right now."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
                if (!isBackendConnected) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Configure Video Endpoint in Settings")
                    }
                }
            }
        }

        // Scene Configuration Card
        item {
            StudioGlassCard(glowAccent = ElectricPurple) {
                Text("Creation Mode", style = MaterialTheme.typography.labelLarge, color = BrightViolet)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    modes.forEach { m ->
                        FilterChip(
                            selected = selectedMode == m,
                            onClick = { selectedMode = m },
                            label = { Text(m) },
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
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Scene Prompt (Hausa or English)") },
                    placeholder = { Text("e.g., A dramatic Kannywood royal arrival outside Kano mud walls, horses, talking drums, and Hausa dialogue at golden sunset") },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricPurple,
                        unfocusedBorderColor = StudioBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = BrightViolet,
                        unfocusedLabelColor = MutedSlate
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_prompt_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text("Environment & Culture", style = MaterialTheme.typography.labelLarge, color = BrightViolet)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    environments.forEach { env ->
                        FilterChip(
                            selected = selectedEnvironment == env,
                            onClick = { selectedEnvironment = env },
                            label = { Text(env) },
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = BrightViolet)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            aspects.forEach { ratio ->
                                FilterChip(
                                    selected = selectedAspect == ratio,
                                    onClick = { selectedAspect = ratio },
                                    label = { Text(ratio) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyberBlue.copy(alpha = 0.25f),
                                        selectedLabelColor = Color.White,
                                        containerColor = MidnightBlue,
                                        labelColor = MutedSlate
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Hausa", "English", "Hausa + English").forEach { lang ->
                        FilterChip(
                            selected = selectedLanguage == lang,
                            onClick = { selectedLanguage = lang },
                            label = { Text("Dialogue: $lang") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricPurple.copy(alpha = 0.28f),
                                selectedLabelColor = Color.White,
                                containerColor = MidnightBlue,
                                labelColor = MutedSlate
                            )
                        )
                    }
                }

                if (selectedMode == "Image-to-Video") {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (referenceBitmap == null) "Attach Starting Frame / Character" else "Starting Frame Attached")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                GlowingPrimaryButton(
                    text = if (planState is UiState.Loading) "Directing Storyboard..." else "Generate AI Storyboard & Script",
                    icon = Icons.Filled.MovieCreation,
                    isLoading = planState is UiState.Loading,
                    onClick = {
                        viewModel.generateStoryboardPlan(
                            prompt = prompt,
                            mode = selectedMode,
                            aspectRatio = selectedAspect,
                            environmentStyle = selectedEnvironment,
                            dialogueLanguage = selectedLanguage
                        )
                    },
                    modifier = Modifier.testTag("generate_storyboard_button")
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text("Submit to Video Render Adapter", style = MaterialTheme.typography.labelLarge, color = BrightViolet)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    providers.forEach { (id, name) ->
                        FilterChip(
                            selected = selectedProvider == id,
                            onClick = { selectedProvider = id },
                            label = { Text(name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyberBlue.copy(alpha = 0.25f),
                                selectedLabelColor = Color.White,
                                containerColor = MidnightBlue,
                                labelColor = MutedSlate
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        viewModel.submitExternalVideoRender(
                            providerId = selectedProvider,
                            endpointUrl = videoBackendEndpoint,
                            prompt = prompt,
                            aspectRatio = selectedAspect,
                            mode = selectedMode
                        )
                    },
                    enabled = !isSubmittingRender,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (isSubmittingRender) "Contacting Render Backend..."
                        else "Render MP4 via ${providers.first { it.first == selectedProvider }.second}"
                    )
                }
            }
        }

        // External Render Adapter Response
        if (renderResult != null) {
            item {
                when (val res = renderResult!!) {
                    is RemoteRenderResult.Success -> {
                        StudioGlassCard(glowAccent = CyberBlue) {
                            Text("${res.providerName} Render Ready", style = MaterialTheme.typography.titleSmall, color = CyberBlue)
                            Text("Job ID: ${res.jobId}", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                            Text("Video URL: ${res.mediaUrl}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                        }
                    }
                    is RemoteRenderResult.Unavailable -> {
                        StudioGlassCard(glowAccent = AmberNotice) {
                            Text("${res.providerName}: ${res.reason}", style = MaterialTheme.typography.titleSmall, color = AmberNotice)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(res.setupGuide, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                        }
                    }
                    is RemoteRenderResult.Failed -> {
                        ErrorNoticeCard("${res.providerName} failed: ${res.message}")
                    }
                }
            }
        }

        // Storyboard Results
        when (val pState = planState) {
            is UiState.Loading -> item {
                StudioGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = ElectricPurple, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Crafting cinematic scenes, camera moves & Hausa dialogue...", color = Color.White)
                    }
                }
            }
            is UiState.Error -> item { ErrorNoticeCard(pState.message) }
            is UiState.Success -> {
                val plan = pState.data
                if (plan != null) {
                    item {
                        StudioGlassCard(glowAccent = CyberBlue) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(plan.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                                    Text(plan.logline, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                                }
                                OutlinedButton(onClick = { viewModel.exportVideoPlan(context, plan, prompt) }) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Export")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Character Consistency Bible", style = MaterialTheme.typography.labelLarge, color = BrightViolet)
                            Text(plan.characterBible, style = MaterialTheme.typography.bodySmall, color = Color.White)
                        }
                    }

                    plan.scenes.forEach { scene ->
                        item(key = "scene_${scene.sceneNumber}") {
                            StudioGlassCard(glowAccent = ElectricPurple) {
                                Text(
                                    text = "Scene ${scene.sceneNumber} • ${scene.durationSec}s • ${scene.cameraMovement}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CyberBlue
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Visual: ${scene.visualPrompt}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Lighting: ${scene.lighting}", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Dialogue: \"${scene.hausaDialogue}\"", style = MaterialTheme.typography.bodySmall, color = BrightViolet)
                                Text("Audio: ${scene.audioCues}", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        viewModel.generateSceneKeyframe(
                                            visualPrompt = "${scene.visualPrompt}. Character consistency: ${plan.characterBible}",
                                            aspectRatio = selectedAspect,
                                            referenceBitmap = referenceBitmap
                                        )
                                    }
                                ) {
                                    Icon(Icons.Filled.VideoCall, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Generate Keyframe (Nano Banana)")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Keyframe Render Preview
        when (val kf = keyframeState) {
            is BitmapGenUiState.Loading -> item {
                StudioGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = CyberBlue, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Rendering scene keyframe with Nano Banana...", color = Color.White)
                    }
                }
            }
            is BitmapGenUiState.Error -> item { ErrorNoticeCard(kf.message) }
            is BitmapGenUiState.Success -> item {
                StudioGlassCard(glowAccent = CyberBlue) {
                    Text("Storyboard Keyframe Preview", style = MaterialTheme.typography.titleSmall, color = CyberBlue)
                    Spacer(modifier = Modifier.height(8.dp))
                    Image(
                        bitmap = kf.bitmap.asImageBitmap(),
                        contentDescription = "Storyboard keyframe",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
            is BitmapGenUiState.Idle -> {}
        }
    }
}
