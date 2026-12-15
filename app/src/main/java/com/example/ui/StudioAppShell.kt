package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ai.GeminiChatAdapter
import com.example.ai.NanoBananaImageAdapter
import com.example.core.SettingsStore
import com.example.core.signOutUser
import com.example.data.StudioRepository
import com.example.ui.theme.BrightViolet
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.MidnightBlue
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StudioBorder
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.ImageAndPhotoViewModel
import com.example.viewmodel.StudioHubViewModel
import com.example.viewmodel.UiState
import com.example.viewmodel.VideoAndMusicViewModel
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore

private data class NavTabItem(
    val route: StudioRoute,
    val label: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioAppShell(
    firebaseUser: FirebaseUser
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val uid = firebaseUser.uid

    val repository = remember(uid) {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        StudioRepository(FirebaseFirestore.getInstance(dbId))
    }
    val settingsStore = remember(context) { SettingsStore(context.applicationContext) }
    val geminiAdapter = remember { GeminiChatAdapter() }
    val imageAdapter = remember { NanoBananaImageAdapter() }

    val hubVm: StudioHubViewModel = viewModel(
        key = "hub_$uid",
        factory = StudioHubViewModel.provideFactory(repository, settingsStore, uid)
    )
    val chatVm: ChatViewModel = viewModel(
        key = "chat_$uid",
        factory = ChatViewModel.provideFactory(repository, geminiAdapter, imageAdapter, uid)
    )
    val imagePhotoVm: ImageAndPhotoViewModel = viewModel(
        key = "img_$uid",
        factory = ImageAndPhotoViewModel.provideFactory(repository, imageAdapter)
    )
    val videoMusicVm: VideoAndMusicViewModel = viewModel(
        key = "vid_$uid",
        factory = VideoAndMusicViewModel.provideFactory(repository, geminiAdapter, imageAdapter)
    )

    LaunchedEffect(uid) {
        hubVm.syncUserProfile(
            displayName = firebaseUser.displayName ?: "Hausa Creator",
            email = firebaseUser.email,
            photoUrl = firebaseUser.photoUrl?.toString()
        )
    }

    val settings by hubVm.settings.collectAsStateWithLifecycle()
    val providerStatuses by hubVm.providerStatuses.collectAsStateWithLifecycle()
    val profileState by hubVm.userProfile.collectAsStateWithLifecycle()
    val projectsState by hubVm.projects.collectAsStateWithLifecycle()
    val downloadsState by hubVm.downloads.collectAsStateWithLifecycle()
    val hubActionMessage by hubVm.actionMessage.collectAsStateWithLifecycle()

    LaunchedEffect(settings.preferredLanguage) {
        chatVm.setLanguageMode(settings.preferredLanguage)
    }

    var currentRoute by rememberSaveable { mutableStateOf(StudioRoute.HOME) }

    // Return to Home on system Back press from secondary screens
    BackHandler(enabled = currentRoute != StudioRoute.HOME) {
        currentRoute = StudioRoute.HOME
    }

    val primaryTabs = listOf(
        NavTabItem(StudioRoute.HOME, "Home", Icons.Filled.Home),
        NavTabItem(StudioRoute.CHAT, "Chat", Icons.AutoMirrored.Filled.Chat),
        NavTabItem(StudioRoute.VIDEO, "Video", Icons.Filled.MovieCreation),
        NavTabItem(StudioRoute.IMAGE, "Images", Icons.Filled.Image),
        NavTabItem(StudioRoute.MUSIC, "Music", Icons.Filled.MusicNote)
    )

    val displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() } ?: "Hausa Creator"
    val projectCount = (projectsState as? UiState.Success)?.data?.size ?: 0
    val downloadCount = (downloadsState as? UiState.Success)?.data?.size ?: 0

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        val isWideScreen = maxWidth >= 720.dp

        Scaffold(
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MidnightBlue.copy(alpha = 0.96f),
                        titleContentColor = Color.White
                    ),
                    navigationIcon = {
                        if (currentRoute != StudioRoute.HOME) {
                            IconButton(
                                onClick = { currentRoute = StudioRoute.HOME },
                                modifier = Modifier.testTag("top_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Home",
                                    tint = CyberBlue
                                )
                            }
                        }
                    },
                    title = {
                        Text(
                            text = if (currentRoute == StudioRoute.HOME) "HAUSA AI VIDEO GENERATOR" else currentRoute.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { currentRoute = StudioRoute.PROJECTS },
                            modifier = Modifier.testTag("top_projects_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderSpecial,
                                contentDescription = "My Projects",
                                tint = if (currentRoute == StudioRoute.PROJECTS) CyberBlue else BrightViolet
                            )
                        }
                        IconButton(
                            onClick = { currentRoute = StudioRoute.PROFILE },
                            modifier = Modifier.testTag("top_profile_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(DeepIndigoSurface)
                                    .border(1.dp, ElectricPurple, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = "Profile",
                                    tint = CyberBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        containerColor = MidnightBlue,
                        contentColor = Color.White
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentRoute = tab.route },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyberBlue,
                                    selectedTextColor = CyberBlue,
                                    indicatorColor = ElectricPurple.copy(alpha = 0.25f),
                                    unselectedIconColor = MutedSlate,
                                    unselectedTextColor = MutedSlate
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MidnightBlue,
                        contentColor = Color.White,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.size(8.dp))
                        primaryTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { currentRoute = tab.route },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CyberBlue,
                                    selectedTextColor = CyberBlue,
                                    indicatorColor = ElectricPurple.copy(alpha = 0.25f),
                                    unselectedIconColor = MutedSlate,
                                    unselectedTextColor = MutedSlate
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 860.dp)
                    ) {
                        when (currentRoute) {
                            StudioRoute.HOME -> DashboardScreen(
                                displayName = displayName,
                                providerStatuses = providerStatuses,
                                projectsState = projectsState,
                                onNavigate = { currentRoute = it }
                            )
                            StudioRoute.CHAT -> AiChatScreen(
                                viewModel = chatVm,
                                autoSpeakReplies = settings.autoSpeakReplies
                            )
                            StudioRoute.VIDEO -> VideoStudioScreen(
                                viewModel = videoMusicVm,
                                defaultAspectRatio = settings.defaultAspectRatio,
                                videoBackendEndpoint = settings.videoBackendEndpoint,
                                onOpenSettings = { currentRoute = StudioRoute.SETTINGS }
                            )
                            StudioRoute.IMAGE -> ImageStudioScreen(
                                viewModel = imagePhotoVm,
                                defaultAspectRatio = settings.defaultAspectRatio
                            )
                            StudioRoute.MUSIC -> MusicStudioScreen(
                                viewModel = videoMusicVm,
                                musicBackendEndpoint = settings.musicBackendEndpoint,
                                onOpenSettings = { currentRoute = StudioRoute.SETTINGS }
                            )
                            StudioRoute.PHOTO_EDIT -> PhotoEditorScreen(viewModel = imagePhotoVm)
                            StudioRoute.VIDEO_EDIT -> VideoEditorScreen(
                                viewModel = videoMusicVm,
                                videoBackendEndpoint = settings.videoBackendEndpoint
                            )
                            StudioRoute.PROJECTS -> ProjectsScreen(
                                projectsState = projectsState,
                                onDeleteProject = { hubVm.deleteProject(it) }
                            )
                            StudioRoute.DOWNLOADS -> DownloadHistoryScreen(
                                downloadsState = downloadsState,
                                onDeleteDownload = { hubVm.deleteDownload(it) }
                            )
                            StudioRoute.PROFILE -> ProfileScreen(
                                displayName = displayName,
                                email = firebaseUser.email,
                                photoUrl = firebaseUser.photoUrl?.toString(),
                                profileState = profileState,
                                projectCount = projectCount,
                                downloadCount = downloadCount,
                                onOpenSettings = { currentRoute = StudioRoute.SETTINGS },
                                onSignOut = {
                                    signOutUser(credentialManager, scope)
                                }
                            )
                            StudioRoute.SETTINGS -> SettingsScreen(
                                settings = settings,
                                actionMessage = hubActionMessage,
                                onLanguageSelected = { hubVm.setPreferredLanguage(it) },
                                onAutoSpeakToggled = { hubVm.setAutoSpeakReplies(it) },
                                onAspectSelected = { hubVm.setDefaultAspectRatio(it) },
                                onSaveEndpoints = { v, m -> hubVm.saveBackendEndpoints(v, m) },
                                onClearMessage = { hubVm.clearMessage() }
                            )
                        }
                    }
                }
            }
        }
    }
}
