package com.example.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.MediaExporter
import com.example.core.StudioSettings
import com.example.data.CreativeProject
import com.example.data.DownloadMediaType
import com.example.data.DownloadRecord
import com.example.data.LanguageMode
import com.example.data.ProjectCategory
import com.example.data.UserProfile
import com.example.ui.theme.BrightViolet
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.MidnightBlue
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.StudioBorder
import com.example.viewmodel.UiState

@Composable
fun ProjectsScreen(
    projectsState: UiState<List<CreativeProject>>,
    onDeleteProject: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf<ProjectCategory?>(null) }
    var inspectedProject by remember { mutableStateOf<CreativeProject?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("My Projects", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text("Cloud-saved scripts, images, photo edits & music lyrics", style = MaterialTheme.typography.bodySmall, color = CyberBlue)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("All") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricPurple.copy(alpha = 0.28f),
                        selectedLabelColor = Color.White,
                        containerColor = MidnightBlue,
                        labelColor = MutedSlate
                    )
                )
                ProjectCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedFilter == cat,
                        onClick = { selectedFilter = cat },
                        label = { Text(cat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricPurple.copy(alpha = 0.28f),
                            selectedLabelColor = Color.White,
                            containerColor = MidnightBlue,
                            labelColor = MutedSlate
                        )
                    )
                }
            }
        }

        when (projectsState) {
            is UiState.Loading -> item { CircularProgressIndicator(color = ElectricPurple) }
            is UiState.Error -> item { ErrorNoticeCard(projectsState.message) }
            is UiState.Success -> {
                val filtered = projectsState.data.filter {
                    selectedFilter == null || it.category == selectedFilter?.name
                }
                if (filtered.isEmpty()) {
                    item {
                        StudioGlassCard {
                            Text(
                                text = "No projects in this category yet. Create content in Chat, Video, Image, Photo, or Music Studio to save it here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { proj ->
                        StudioGlassCard(
                            onClick = { inspectedProject = proj },
                            glowAccent = ElectricPurple
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${ProjectCategory.fromRaw(proj.category).label} • ${proj.provider}", style = MaterialTheme.typography.labelSmall, color = CyberBlue)
                                }
                                IconButton(onClick = { MediaExporter.shareText(context, proj.outputSummary, proj.title) }) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share project", tint = BrightViolet)
                                }
                                IconButton(onClick = { onDeleteProject(proj.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete project", tint = MutedSlate)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(proj.outputSummary, style = MaterialTheme.typography.bodySmall, color = MutedSlate, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    if (inspectedProject != null) {
        val p = inspectedProject!!
        AlertDialog(
            onDismissRequest = { inspectedProject = null },
            containerColor = MidnightBlue,
            titleContentColor = Color.White,
            textContentColor = MutedSlate,
            title = { Text(p.title) },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    item {
                        Text("Provider: ${p.provider}", style = MaterialTheme.typography.labelSmall, color = CyberBlue)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(p.outputSummary, style = MaterialTheme.typography.bodySmall, color = Color.White)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    MediaExporter.shareText(context, p.outputSummary, p.title)
                    inspectedProject = null
                }) { Text("Share") }
            },
            dismissButton = {
                TextButton(onClick = { inspectedProject = null }) { Text("Close") }
            }
        )
    }
}

@Composable
fun DownloadHistoryScreen(
    downloadsState: UiState<List<DownloadRecord>>,
    onDeleteDownload: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Download History", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text("Exported images, scripts, lyrics & production specs", style = MaterialTheme.typography.bodySmall, color = CyberBlue)
        }

        when (downloadsState) {
            is UiState.Loading -> item { CircularProgressIndicator(color = CyberBlue) }
            is UiState.Error -> item { ErrorNoticeCard(downloadsState.message) }
            is UiState.Success -> {
                if (downloadsState.data.isEmpty()) {
                    item {
                        StudioGlassCard {
                            Text("No downloads logged yet. Download an image, storyboard script, or song lyrics to track it here.", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                        }
                    }
                } else {
                    items(downloadsState.data, key = { it.id }) { dl ->
                        StudioGlassCard(glowAccent = CyberBlue) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dl.fileName, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${DownloadMediaType.fromRaw(dl.mediaType).label} • ${dl.provider} • ${(dl.sizeBytes / 1024).coerceAtLeast(1)} KB",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CyberBlue
                                    )
                                }
                                IconButton(onClick = { onDeleteDownload(dl.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove download record", tint = MutedSlate)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    displayName: String,
    email: String?,
    photoUrl: String?,
    profileState: UiState<UserProfile?>,
    projectCount: Int,
    downloadCount: Int,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudioGlassCard(glowAccent = ElectricPurple) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = "User avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, CyberBlue, CircleShape)
                        )
                    } else {
                        Surface(
                            color = DeepIndigoSurface,
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = "Default profile icon",
                                tint = CyberBlue,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(displayName, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        if (!email.isNullOrBlank()) {
                            Text(email, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                        }
                        val langLabel = (profileState as? UiState.Success)?.data?.preferredLanguage ?: "BILINGUAL"
                        Text("Preferred Mode: $langLabel", style = MaterialTheme.typography.labelSmall, color = CyberBlue)
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StudioGlassCard(modifier = Modifier.weight(1f), glowAccent = CyberBlue) {
                    Text(projectCount.toString(), style = MaterialTheme.typography.headlineMedium, color = CyberBlue)
                    Text("Saved Projects", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                }
                StudioGlassCard(modifier = Modifier.weight(1f), glowAccent = ElectricPurple) {
                    Text(downloadCount.toString(), style = MaterialTheme.typography.headlineMedium, color = BrightViolet)
                    Text("Downloads", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                }
            }
        }

        item {
            ShareAppSection(modifier = Modifier.testTag("profile_share_app_section"))
        }

        item {
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Studio Preferences & Provider Endpoints")
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonError.copy(alpha = 0.2f), contentColor = CrimsonError),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    actionMessage: String?,
    onLanguageSelected: (LanguageMode) -> Unit,
    onAutoSpeakToggled: (Boolean) -> Unit,
    onAspectSelected: (String) -> Unit,
    onSaveEndpoints: (String, String) -> Unit,
    onClearMessage: () -> Unit
) {
    var videoUrl by remember(settings.videoBackendEndpoint) { mutableStateOf(settings.videoBackendEndpoint) }
    var musicUrl by remember(settings.musicBackendEndpoint) { mutableStateOf(settings.musicBackendEndpoint) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Studio Settings", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text("Language defaults, voice playback & external AI provider endpoints", style = MaterialTheme.typography.bodySmall, color = CyberBlue)
        }

        if (actionMessage != null) {
            item {
                Surface(color = DeepIndigoSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(actionMessage, style = MaterialTheme.typography.bodySmall, color = CyberBlue)
                        TextButton(onClick = onClearMessage) { Text("OK") }
                    }
                }
            }
        }

        item {
            StudioGlassCard(glowAccent = ElectricPurple) {
                Text("Preferred Language Mode", style = MaterialTheme.typography.titleSmall, color = Color.White)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LanguageMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.preferredLanguage == mode,
                            onClick = { onLanguageSelected(mode) },
                            label = { Text(mode.displayLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricPurple.copy(alpha = 0.28f),
                                selectedLabelColor = Color.White,
                                containerColor = MidnightBlue,
                                labelColor = MutedSlate
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Speak AI Chat Replies", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text("Automatically read new assistant replies aloud", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    }
                    Switch(checked = settings.autoSpeakReplies, onCheckedChange = onAutoSpeakToggled)
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Default Aspect Ratio", style = MaterialTheme.typography.titleSmall, color = Color.White)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("9:16", "16:9", "1:1").forEach { ratio ->
                        FilterChip(
                            selected = settings.defaultAspectRatio == ratio,
                            onClick = { onAspectSelected(ratio) },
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

        item {
            StudioGlassCard(glowAccent = CyberBlue) {
                Text("External Video & Music Provider Proxies", style = MaterialTheme.typography.titleSmall, color = Color.White)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Connect your own secure Node.js/Cloud Run server proxy for Google Veo, Kling AI, Runway Gen-4, or Google Lyria. Secret API keys stay on your server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = { videoUrl = it },
                    label = { Text("Video Render Proxy URL (Veo / Kling / Runway)") },
                    placeholder = { Text("https://your-studio-api.run.app/api/video") },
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
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = musicUrl,
                    onValueChange = { musicUrl = it },
                    label = { Text("Music Render Proxy URL (Google Lyria)") },
                    placeholder = { Text("https://your-studio-api.run.app/api/music") },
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
                    text = "Save Provider Endpoints",
                    icon = Icons.Filled.Save,
                    onClick = { onSaveEndpoints(videoUrl, musicUrl) }
                )
            }
        }
    }
}
