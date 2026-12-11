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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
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
import com.example.ui.theme.DeepPurpleContainer
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.MidnightBlue
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.StudioBorder
import com.example.viewmodel.BitmapGenUiState
import com.example.viewmodel.ImageAndPhotoViewModel
import com.example.viewmodel.PhotoEditTool
import kotlinx.coroutines.launch

@Composable
fun PhotoEditorScreen(
    viewModel: ImageAndPhotoViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.photoEditState.collectAsStateWithLifecycle()
    val feedback by viewModel.exportFeedback.collectAsStateWithLifecycle()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedTool by remember { mutableStateOf(PhotoEditTool.REPLACE_BG) }
    var customDetails by remember { mutableStateOf("") }
    var showBefore by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                sourceBitmap = MediaExporter.decodeBitmapFromUri(context, uri, 1280)
                showBefore = false
            }
        }
    }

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
                    Text("AI Photo Editor", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text("Identity-preserving BG swap, outfit edit & retouch", style = MaterialTheme.typography.bodySmall, color = CyberBlue)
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
            StudioGlassCard(glowAccent = ElectricPurple) {
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("photo_editor_pick_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (sourceBitmap == null) "Upload Photo from Gallery" else "Choose Different Photo")
                }

                if (sourceBitmap != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Image(
                        bitmap = sourceBitmap!!.asImageBitmap(),
                        contentDescription = "Source photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Select AI Edit Tool", style = MaterialTheme.typography.labelLarge, color = BrightViolet)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PhotoEditTool.entries.forEach { tool ->
                        FilterChip(
                            selected = selectedTool == tool,
                            onClick = { selectedTool = tool },
                            label = { Text(tool.title) },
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
                val detailHint = when (selectedTool) {
                    PhotoEditTool.REPLACE_BG -> "Describe new background (e.g., Kano Emir Palace courtyard at sunset)"
                    PhotoEditTool.CHANGE_CLOTHING -> "Describe outfit (e.g., royal white embroidered babban riga and hula)"
                    PhotoEditTool.REMOVE_OBJECT -> "Describe object to remove (e.g., person in background on left)"
                    else -> "Optional extra studio instructions..."
                }
                OutlinedTextField(
                    value = customDetails,
                    onValueChange = { customDetails = it },
                    label = { Text("Edit Details") },
                    placeholder = { Text(detailHint) },
                    minLines = 2,
                    maxLines = 4,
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
                        .testTag("photo_editor_instruction_input")
                )

                Spacer(modifier = Modifier.height(14.dp))
                GlowingPrimaryButton(
                    text = if (state is BitmapGenUiState.Loading) "Applying AI Edit..." else "Apply ${selectedTool.title}",
                    icon = Icons.Filled.AutoFixHigh,
                    isLoading = state is BitmapGenUiState.Loading,
                    enabled = sourceBitmap != null,
                    onClick = { viewModel.editPhoto(sourceBitmap, selectedTool, customDetails) },
                    modifier = Modifier.testTag("apply_photo_edit_button")
                )
            }
        }

        item {
            when (val current = state) {
                is BitmapGenUiState.Idle -> {
                    StudioGlassCard {
                        Text(
                            text = "Upload a portrait or photo above and select an edit tool. Nano Banana preserves the person's identity while updating backgrounds, outfits, or lighting.",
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
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = CyberBlue)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Editing photo while preserving identity...", style = MaterialTheme.typography.titleSmall, color = Color.White)
                            }
                        }
                    }
                }
                is BitmapGenUiState.Error -> {
                    ErrorNoticeCard(current.message)
                }
                is BitmapGenUiState.Success -> {
                    val displayed = if (showBefore && sourceBitmap != null) sourceBitmap!! else current.bitmap
                    StudioGlassCard(glowAccent = CyberBlue) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (showBefore) "Original Photo" else "Edited Result (${selectedTool.title})",
                                style = MaterialTheme.typography.titleSmall,
                                color = CyberBlue
                            )
                            TextButton(onClick = { showBefore = !showBefore }) {
                                Icon(Icons.Filled.Compare, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (showBefore) "Show After" else "Compare Before")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Image(
                            bitmap = displayed.asImageBitmap(),
                            contentDescription = "Edited photo result",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.saveAndDownloadImage(
                                        context = context,
                                        bitmap = current.bitmap,
                                        title = "Edited_${selectedTool.name}",
                                        prompt = current.promptUsed,
                                        providerLabel = current.modelLabel,
                                        aspectRatio = "1:1",
                                        category = ProjectCategory.PHOTO_EDIT
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download")
                            }
                            OutlinedButton(
                                onClick = { MediaExporter.shareBitmap(context, current.bitmap, "Hausa AI Photo Edit") },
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
