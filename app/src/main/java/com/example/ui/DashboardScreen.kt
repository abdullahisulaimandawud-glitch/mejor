package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.ProviderStatusCard
import com.example.data.CreativeProject
import com.example.data.ProjectCategory
import com.example.ui.theme.BrightViolet
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.MidnightBlue
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StudioBorder
import com.example.viewmodel.UiState

enum class StudioRoute(val label: String) {
    HOME("Home"),
    CHAT("AI Chat"),
    VIDEO("Video"),
    IMAGE("Images"),
    MUSIC("Music"),
    PHOTO_EDIT("Photo Edit"),
    VIDEO_EDIT("Video Edit"),
    PROJECTS("Projects"),
    DOWNLOADS("Downloads"),
    PROFILE("Profile"),
    SETTINGS("Settings")
}

private data class StudioTile(
    val route: StudioRoute,
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector,
    val accent: Color,
    val tag: String
)

@Composable
fun DashboardScreen(
    displayName: String,
    providerStatuses: List<ProviderStatusCard>,
    projectsState: UiState<List<CreativeProject>>,
    onNavigate: (StudioRoute) -> Unit
) {
    val tiles = listOf(
        StudioTile(
            route = StudioRoute.CHAT,
            title = "Hausa AI Chat",
            subtitle = "Voice, vision & fluent Hausa/English assistant",
            badge = "Gemini Live",
            icon = Icons.AutoMirrored.Filled.Chat,
            accent = CyberBlue,
            tag = "tile_ai_chat"
        ),
        StudioTile(
            route = StudioRoute.VIDEO,
            title = "Video Generator",
            subtitle = "Cinema storyboards, keyframes & Veo/Kling adapters",
            badge = "Director + Adapters",
            icon = Icons.Filled.MovieCreation,
            accent = ElectricPurple,
            tag = "tile_video_gen"
        ),
        StudioTile(
            route = StudioRoute.IMAGE,
            title = "Image Generator",
            subtitle = "Photorealistic portraits, 3D & African fashion",
            badge = "Nano Banana",
            icon = Icons.Filled.Image,
            accent = NeonMagenta,
            tag = "tile_image_gen"
        ),
        StudioTile(
            route = StudioRoute.MUSIC,
            title = "Music Generator",
            subtitle = "Hausa, Afrobeats, Gospel & Lyria audio adapter",
            badge = "Songwriter + Lyria",
            icon = Icons.Filled.MusicNote,
            accent = CyberBlue,
            tag = "tile_music_gen"
        ),
        StudioTile(
            route = StudioRoute.PHOTO_EDIT,
            title = "AI Photo Editor",
            subtitle = "Remove BG, swap outfits, retouch & preserve face",
            badge = "Nano Banana Edit",
            icon = Icons.Filled.AutoFixHigh,
            accent = ElectricPurple,
            tag = "tile_photo_edit"
        ),
        StudioTile(
            route = StudioRoute.VIDEO_EDIT,
            title = "AI Video Editor",
            subtitle = "Clip preview, bilingual Hausa subtitles & cues",
            badge = "Editor Suite",
            icon = Icons.Filled.VideoSettings,
            accent = NeonMagenta,
            tag = "tile_video_edit"
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        1.5.dp,
                        Brush.linearGradient(listOf(ElectricPurple, CyberBlue)),
                        RoundedCornerShape(24.dp)
                    )
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_studio,
                    contentDescription = "Hausa AI Video Generator Studio Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ObsidianBlack.copy(alpha = 0.25f),
                                    MidnightBlue.copy(alpha = 0.88f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = ElectricPurple.copy(alpha = 0.26f),
                            shape = CircleShape,
                            modifier = Modifier.border(1.dp, BrightViolet.copy(alpha = 0.6f), CircleShape)
                        ) {
                            Text(
                                text = "BARKA DA ZUWA, ${displayName.uppercase().take(18)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrightViolet,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            color = MidnightBlue.copy(alpha = 0.8f),
                            shape = CircleShape,
                            modifier = Modifier
                                .border(1.dp, StudioBorder, CircleShape)
                                .clickable { onNavigate(StudioRoute.SETTINGS) }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Open Settings",
                                tint = CyberBlue,
                                modifier = Modifier.padding(8.dp).size(18.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "HAUSA AI VIDEO GENERATOR",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Create cinema scenes, portraits, Hausa stories, and Afrobeats music in one unified studio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Quick Utility Chips (Projects & Downloads)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StudioGlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_projects_card"),
                    glowAccent = CyberBlue,
                    onClick = { onNavigate(StudioRoute.PROJECTS) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.FolderSpecial,
                            contentDescription = null,
                            tint = CyberBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "My Projects",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                    }
                }
                StudioGlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_downloads_card"),
                    glowAccent = NeonMagenta,
                    onClick = { onNavigate(StudioRoute.DOWNLOADS) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            tint = NeonMagenta,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Downloads",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Studios Grid
        item {
            SectionTitle(
                title = "Creative AI Studios",
                subtitle = "Tap any studio to create with Hausa & global AI tools"
            )
        }

        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = if (maxWidth > 680.dp) 3 else 2
                val rows = tiles.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { tile ->
                                StudioGlassCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag(tile.tag),
                                    glowAccent = tile.accent,
                                    onClick = { onNavigate(tile.route) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(tile.accent.copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = tile.icon,
                                                contentDescription = null,
                                                tint = tile.accent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Surface(
                                            color = DeepIndigoSurface,
                                            shape = CircleShape,
                                            modifier = Modifier.border(1.dp, StudioBorder, CircleShape)
                                        ) {
                                            Text(
                                                text = tile.badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MutedSlate,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = tile.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = tile.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Provider Connection Matrix
        item {
            SectionTitle(
                title = "AI Provider Adapters",
                subtitle = "Live connection status across Gemini, Nano Banana, Veo, Kling, Runway & Lyria"
            )
        }

        items(providerStatuses, key = { it.id }) { card ->
            StudioGlassCard(glowAccent = StudioBorder) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = card.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = card.capability,
                            style = MaterialTheme.typography.bodySmall,
                            color = BrightViolet
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    ProviderStatusPill(status = card.status)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = card.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }
        }

        // Recent Cloud Projects
        item {
            SectionTitle(
                title = "Recent Cloud Projects",
                subtitle = "Synced with Firestore under your Google account"
            )
        }

        when (projectsState) {
            is UiState.Loading -> item {
                Text("Loading projects...", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
            }
            is UiState.Error -> item {
                ErrorNoticeCard(projectsState.message)
            }
            is UiState.Success -> {
                val recent = projectsState.data.take(3)
                if (recent.isEmpty()) {
                    item {
                        StudioGlassCard {
                            Text(
                                text = "No saved projects yet. Generate a Hausa chat script, image, or storyboard to save it here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                        }
                    }
                } else {
                    items(recent, key = { it.id }) { proj ->
                        StudioGlassCard(
                            onClick = { onNavigate(StudioRoute.PROJECTS) },
                            glowAccent = ElectricPurple
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = proj.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = ElectricPurple.copy(alpha = 0.2f),
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = ProjectCategory.fromRaw(proj.category).label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrightViolet,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = proj.outputSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Share App Section
        item {
            SectionTitle(
                title = "Share With Creators",
                subtitle = "Invite friends to try Hausa AI chat, video, images & music"
            )
        }

        item {
            ShareAppSection(modifier = Modifier.testTag("dashboard_share_app_section"))
        }
    }
}
