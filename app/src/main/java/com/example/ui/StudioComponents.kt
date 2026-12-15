package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.ProviderConnectionStatus
import com.example.core.MediaExporter
import com.example.ui.theme.AmberNotice
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.EmeraldConnected
import com.example.ui.theme.MidnightBlue
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.StudioBorder

@Composable
fun StudioGlassCard(
    modifier: Modifier = Modifier,
    glowAccent: Color = ElectricPurple,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val baseMod = modifier
        .clip(RoundedCornerShape(20.dp))
        .background(
            Brush.verticalGradient(
                listOf(
                    DeepIndigoSurface.copy(alpha = 0.92f),
                    MidnightBlue.copy(alpha = 0.96f)
                )
            )
        )
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(glowAccent.copy(alpha = 0.55f), StudioBorder.copy(alpha = 0.6f))
            ),
            shape = RoundedCornerShape(20.dp)
        )
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Column(
        modifier = baseMod.padding(16.dp),
        content = content
    )
}

@Composable
fun GlowingPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isLoading: Boolean = false,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = DeepIndigoSurface
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.height(52.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(
                    if (enabled) {
                        Brush.horizontalGradient(listOf(ElectricPurple, NeonMagenta, CyberBlue))
                    } else {
                        Brush.horizontalGradient(listOf(DeepIndigoSurface, DeepIndigoSurface))
                    },
                    shape = RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 18.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) Color.White else MutedSlate
                )
            }
        }
    }
}

@Composable
fun ProviderStatusPill(status: ProviderConnectionStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        ProviderConnectionStatus.CONNECTED -> EmeraldConnected.copy(alpha = 0.18f) to EmeraldConnected
        ProviderConnectionStatus.BACKEND_REQUIRED -> AmberNotice.copy(alpha = 0.18f) to AmberNotice
        ProviderConnectionStatus.BLAZE_REQUIRED -> CyberBlue.copy(alpha = 0.18f) to CyberBlue
    }
    Surface(
        color = bg,
        shape = CircleShape,
        modifier = modifier.border(1.dp, fg.copy(alpha = 0.5f), CircleShape)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = status.badgeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ErrorNoticeCard(message: String, modifier: Modifier = Modifier) {
    Surface(
        color = CrimsonContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, CrimsonError.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
fun SectionTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )
        }
    }
}

@Composable
fun ShareAppSection(
    modifier: Modifier = Modifier,
    appUrl: String = "https://ais-pre-mmowc6cmflfe3dqi2rvg6d-1025041917571.europe-west2.run.app"
) {
    val context = LocalContext.current
    var selectedLang by remember { mutableStateOf("Bilingual") }
    var copiedNotice by remember { mutableStateOf(false) }

    val inviteMessage = when (selectedLang) {
        "Hausa" -> "Gwada HAUSA AI VIDEO GENERATOR! Yi hira da AI cikin harshen Hausa, kirkiri bidiyo, hotuna, da wakokin Afrobeats kyauta a nan: $appUrl"
        "English" -> "Try HAUSA AI VIDEO GENERATOR! Create fluent Hausa & English AI chats, cinema video storyboards, images, photo edits, and Afrobeats music: $appUrl"
        else -> "Gwada HAUSA AI VIDEO GENERATOR! Fluent Hausa & English AI Chat, Video Storyboards, Nano Banana Images & Afrobeats Music Studio: $appUrl"
    }

    StudioGlassCard(
        modifier = modifier.fillMaxWidth(),
        glowAccent = NeonMagenta
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Share Hausa AI Studio",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Raba wannan manhaja tare da abokai • Invite fellow creators",
                    style = MaterialTheme.typography.bodySmall,
                    color = CyberBlue
                )
            }
            Surface(
                color = NeonMagenta.copy(alpha = 0.2f),
                shape = CircleShape,
                modifier = Modifier.border(1.dp, NeonMagenta.copy(alpha = 0.55f), CircleShape)
            ) {
                Text(
                    text = "Share App",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Bilingual", "Hausa", "English").forEach { lang ->
                val active = selectedLang == lang
                FilterChip(
                    selected = active,
                    onClick = {
                        selectedLang = lang
                        copiedNotice = false
                    },
                    label = { Text(lang) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricPurple.copy(alpha = 0.3f),
                        selectedLabelColor = Color.White,
                        containerColor = MidnightBlue,
                        labelColor = MutedSlate
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            color = MidnightBlue.copy(alpha = 0.9f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, StudioBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
        ) {
            Text(
                text = inviteMessage,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.padding(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlowingPrimaryButton(
                text = "Share App",
                icon = Icons.Filled.Share,
                onClick = {
                    MediaExporter.shareText(
                        context = context,
                        text = inviteMessage,
                        title = "HAUSA AI VIDEO GENERATOR"
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("share_app_button")
            )
            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(
                        ClipData.newPlainText("Hausa AI Studio Link", inviteMessage)
                    )
                    copiedNotice = true
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(52.dp)
                    .weight(1f)
                    .testTag("copy_app_link_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = null,
                    tint = if (copiedNotice) EmeraldConnected else CyberBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (copiedNotice) "Link Copied!" else "Copy Invite",
                    color = if (copiedNotice) EmeraldConnected else CyberBlue,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
