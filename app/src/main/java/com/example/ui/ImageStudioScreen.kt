package com.example.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ProviderConnectionStatus
import com.example.core.MediaExporter
import com.example.data.ProjectCategory
import com.example.ui.theme.BrightViolet
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.DeepPurpleContainer
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.MidnightBlue
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.StudioBorder
import com.example.viewmodel.BitmapGenUiState
import com.example.viewmodel.ImageAndPhotoViewModel
import kotlinx.coroutines.launch

@Composable
fun ImageStudioScreen(
    viewModel: ImageAndPhotoViewModel,
    defaultAspectRatio: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.imageGenState.collectAsStateWithLifecycle()
    val feedback by viewModel.exportFeedback.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("") }
    var selectedAspect by remember(defaultAspectRatio) { mutableStateOf(defaultAspectRatio) }
    var selectedStyle by remember { mutableStateOf("Photorealistic African Cinema") }
    var useProQuality by remember { mutableStateOf(false) }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                referenceBitmap = MediaExporter.decodeBitmapFromUri(context, uri, 1024)
            }
        }
    }

    val presets = listOf(
        "Photorealistic African Cinema",
        "Hausa Royal Babban Riga Portrait",
        "3D Pixar-Style Character",
        "Kano Heritage Architecture",
        "Afrofuturistic Neon Fashion"
    )
    val ratios = listOf("9:16", "16:9", "1:1", "4:3", "3:4")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI Image Generator", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text("Nano Banana 2.1 & Pro • Text & Reference-to-Image", style = MaterialTheme.typography.bodySmall, color = CyberBlue)
                }
                ProviderStatusPill(ProviderConnectionStatus.CONNECTED)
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
            StudioGlassCard(glowAccent = NeonMagenta) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Describe your image (Hausa or English)") },
                    placeholder = { Text("e.g., A Northern Nigerian royal filmmaker in embroidered indigo babban riga standing inside Kano palace courtyard at golden hour, 85mm lens") },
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
                        .testTag("image_prompt_input")
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text("Style & Culture Direction", style = MaterialTheme.typography.labelLarge, color = BrightViolet)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { style ->
                        FilterChip(
                            selected = selectedStyle == style,
                            onClick = { selectedStyle = style },
                            label = { Text(style) },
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
                Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = BrightViolet)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ratios.forEach { ratio ->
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

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Nano Banana Pro Quality", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text("Higher detail rendering (requires Blaze quota)", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    }
                    Switch(checked = useProQuality, onCheckedChange = { useProQuality = it })
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("image_reference_picker")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (referenceBitmap == null) "Attach Reference Face/Photo" else "Change Reference")
                    }
                    if (referenceBitmap != null) {
                        Box(modifier = Modifier.size(44.dp)) {
                            Image(
                                bitmap = referenceBitmap!!.asImageBitmap(),
                                contentDescription = "Reference photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            IconButton(
                                onClick = { referenceBitmap = null },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(20.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove reference", tint = Color.White)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                GlowingPrimaryButton(
                    text = if (state is BitmapGenUiState.Loading) "Synthesizing Image (30-60s)..." else "Generate Image",
                    icon = Icons.Filled.AutoAwesome,
                    isLoading = state is BitmapGenUiState.Loading,
                    onClick = {
                        viewModel.generateImage(
                            prompt = prompt,
                            stylePreset = selectedStyle,
                            aspectRatio = selectedAspect,
                            referenceBitmap = referenceBitmap,
                            useProQuality = useProQuality
                        )
                    },
                    modifier = Modifier.testTag("generate_image_button")
                )
            }
        }

        // Result Viewport
        item {
            when (val current = state) {
                is BitmapGenUiState.Idle -> {
                    StudioGlassCard {
                        Text(
                            text = "Generated images from Nano Banana will appear here. Requires Firebase Blaze billing active on the provisioned project.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }
                is BitmapGenUiState.Loading -> {
                    StudioGlassCard(glowAccent = CyberBlue) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = CyberBlue)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Rendering with Nano Banana...", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Text("High-resolution synthesis typically takes 25-60 seconds", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                            }
                        }
                    }
                }
                is BitmapGenUiState.Error -> {
                    ErrorNoticeCard(current.message)
                }
                is BitmapGenUiState.Success -> {
                    StudioGlassCard(glowAccent = ElectricPurple) {
                        Image(
                            bitmap = current.bitmap.asImageBitmap(),
                            contentDescription = "Generated AI image",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Model: ${current.modelLabel} • Aspect: $selectedAspect",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberBlue
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.saveAndDownloadImage(
                                        context = context,
                                        bitmap = current.bitmap,
                                        title = prompt.take(40).ifBlank { "Hausa_AI_Image" },
                                        prompt = current.promptUsed,
                                        providerLabel = current.modelLabel,
                                        aspectRatio = selectedAspect,
                                        category = ProjectCategory.IMAGE
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("download_image_button")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download")
                            }
                            OutlinedButton(
                                onClick = {
                                    MediaExporter.shareBitmap(context, current.bitmap, "Hausa AI Image")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share")
                            }
                        }
                    }
                }
            }
        }
    }
}
