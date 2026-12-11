package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.MediaExporter
import com.example.data.ChatMessageDoc
import com.example.data.LanguageMode
import com.example.ui.theme.BrightViolet
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.DeepIndigoSurface
import com.example.ui.theme.DeepPurpleContainer
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.MidnightBlue
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.StudioBorder
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.UiState
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    viewModel: ChatViewModel,
    autoSpeakReplies: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val threadsState by viewModel.threads.collectAsStateWithLifecycle()
    val activeThreadId by viewModel.activeThreadId.collectAsStateWithLifecycle()
    val messagesState by viewModel.messages.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()
    val savedNotice by viewModel.savedNotice.collectAsStateWithLifecycle()
    val languageMode by viewModel.languageMode.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf<String?>(null) }

    // TextToSpeech for natural voice playback
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }
        instance
    }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
            speechRecognizer?.destroy()
        }
    }

    fun speakText(text: String) {
        if (!ttsReady) return
        val locale = if (languageMode == LanguageMode.HAUSA) Locale("ha", "NG") else Locale("en", "NG")
        val res = tts.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.language = Locale.US
        }
        tts.speak(text.take(1600), TextToSpeech.QUEUE_FLUSH, null, "hausa_chat_tts")
    }

    fun startVoiceRecognition() {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            voiceStatus = "Speech recognition service is not available on this device."
            return
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                voiceStatus = "Listening (${if (languageMode == LanguageMode.HAUSA) "Hausa" else "English/Hausa"})..."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }
            override fun onError(error: Int) {
                isListening = false
                voiceStatus = "Voice input stopped (code $error). Try speaking clearly or type."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                voiceStatus = null
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) voiceStatus = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                if (languageMode == LanguageMode.HAUSA) "ha-NG" else "en-NG"
            )
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecognition()
        } else {
            voiceStatus = "Microphone permission is needed for voice input."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                attachedBitmap = MediaExporter.decodeBitmapFromUri(context, uri, 1024)
            }
        }
    }

    val listState = rememberLazyListState()
    val messagesList = (messagesState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(messagesList.size, streamingText) {
        if (messagesList.isNotEmpty() || !streamingText.isNullOrEmpty()) {
            val lastIdx = (messagesList.size + (if (streamingText != null) 1 else 0) - 1).coerceAtLeast(0)
            listState.animateScrollToItem(lastIdx)
        }
    }

    // Auto-speak new completed model messages if enabled
    var lastSpokenId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(messagesList.lastOrNull()?.id, autoSpeakReplies) {
        val last = messagesList.lastOrNull()
        if (autoSpeakReplies && last != null && last.role == "MODEL" && last.id != lastSpokenId) {
            lastSpokenId = last.id
            speakText(last.text)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        // Top Header & Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hausa AI Assistant",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Text(
                    text = "Gemini 4 Hydrogen • Hausa, Pidgin & English",
                    style = MaterialTheme.typography.bodySmall,
                    color = CyberBlue
                )
            }
            Row {
                IconButton(
                    onClick = { showHistorySheet = true },
                    modifier = Modifier.testTag("chat_history_button")
                ) {
                    Icon(Icons.Filled.History, contentDescription = "Chat History", tint = BrightViolet)
                }
                IconButton(
                    onClick = { viewModel.startNewChat() },
                    modifier = Modifier.testTag("new_chat_button")
                ) {
                    Icon(Icons.Filled.AddComment, contentDescription = "New Chat", tint = CyberBlue)
                }
            }
        }

        // Language Mode Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LanguageMode.entries.forEach { mode ->
                val selected = languageMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.setLanguageMode(mode) },
                    label = { Text("${mode.displayLabel} (${mode.hausaLabel})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricPurple.copy(alpha = 0.28f),
                        selectedLabelColor = Color.White,
                        containerColor = DeepIndigoSurface,
                        labelColor = MutedSlate
                    )
                )
            }
        }

        if (savedNotice != null) {
            Surface(
                color = DeepPurpleContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(savedNotice.orEmpty(), style = MaterialTheme.typography.bodySmall, color = Color.White)
                    TextButton(onClick = { viewModel.clearNotices() }) { Text("OK") }
                }
            }
        }

        if (errorBanner != null) {
            ErrorNoticeCard(
                message = errorBanner.orEmpty(),
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        if (voiceStatus != null) {
            Surface(
                color = MidnightBlue,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .border(1.dp, CyberBlue.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(voiceStatus.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CyberBlue)
                    if (isListening) {
                        IconButton(onClick = {
                            speechRecognizer?.stopListening()
                            isListening = false
                        }) {
                            Icon(Icons.Filled.Stop, contentDescription = "Stop listening", tint = NeonMagenta)
                        }
                    }
                }
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messagesList.isEmpty() && streamingText == null) {
                item {
                    StudioGlassCard(glowAccent = ElectricPurple) {
                        Text(
                            text = "Sannu! Ni ne mataimakin ka na Hausa AI.",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Ask anything in Hausa or English, attach a photo, speak with your mic, or pick a creative starter below:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        val starters = listOf(
                            "Rubuta min labarin fim na Kannywood mai ban sha'awa a Kano.",
                            "Explain how AI video generation works in simple Hausa.",
                            "Fassara 'Karin magana' 5 na Hausa zuwa Turanci da ma'anarsu.",
                            "Write a cinematic Veo prompt featuring Northern Nigerian architecture at sunset."
                        )
                        starters.forEach { starter ->
                            Surface(
                                color = MidnightBlue,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                                    .clickable {
                                        inputText = starter
                                    }
                            ) {
                                Text(
                                    text = starter,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrightViolet,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            items(messagesList, key = { it.id }) { msg ->
                val prevUserPrompt = remember(messagesList, msg.id) {
                    val idx = messagesList.indexOfFirst { it.id == msg.id }
                    if (idx > 0) messagesList[idx - 1].text else "Hausa AI Chat"
                }
                ChatBubble(
                    message = msg,
                    onSpeak = { speakText(msg.text) },
                    onSaveProject = { viewModel.saveMessageAsProject(prevUserPrompt, msg.text) },
                    onShare = { MediaExporter.shareText(context, msg.text, "Hausa AI Chat") }
                )
            }

            if (streamingText != null) {
                item(key = "streaming_bubble") {
                    Surface(
                        color = DeepIndigoSurface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CyberBlue.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    color = CyberBlue,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Gemini is thinking...", style = MaterialTheme.typography.labelSmall, color = CyberBlue)
                            }
                            if (!streamingText.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(streamingText.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Attached image preview
        if (attachedBitmap != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DeepIndigoSurface)
                    .padding(6.dp)
            ) {
                Image(
                    bitmap = attachedBitmap!!.asImageBitmap(),
                    contentDescription = "Attached image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Photo attached for Gemini Vision", style = MaterialTheme.typography.bodySmall, color = Color.White)
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { attachedBitmap = null }) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove attachment", tint = MutedSlate)
                }
            }
        }

        // Input Composer Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(DeepIndigoSurface)
                    .testTag("chat_attach_photo_button")
            ) {
                Icon(Icons.Filled.Image, contentDescription = "Attach Photo", tint = CyberBlue)
            }

            IconButton(
                onClick = {
                    if (isListening) {
                        speechRecognizer?.stopListening()
                        isListening = false
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) startVoiceRecognition()
                        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (isListening) NeonMagenta.copy(alpha = 0.3f) else DeepIndigoSurface)
                    .testTag("chat_voice_button")
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = "Voice Input",
                    tint = if (isListening) NeonMagenta else BrightViolet
                )
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = if (languageMode == LanguageMode.HAUSA) "Rubuta tambaya da Hausa..." else "Ask in Hausa or English...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                },
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricPurple,
                    unfocusedBorderColor = StudioBorder,
                    focusedContainerColor = MidnightBlue,
                    unfocusedContainerColor = MidnightBlue,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input")
            )

            IconButton(
                onClick = {
                    val toSend = inputText
                    val img = attachedBitmap
                    inputText = ""
                    attachedBitmap = null
                    viewModel.sendMessage(toSend, img)
                },
                enabled = !isSending && (inputText.isNotBlank() || attachedBitmap != null),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(ElectricPurple, CyberBlue))
                    )
                    .testTag("chat_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send Message",
                    tint = Color.White
                )
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            containerColor = MidnightBlue,
            contentColor = Color.White
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Conversation History", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Spacer(modifier = Modifier.height(10.dp))
                when (val tState = threadsState) {
                    is UiState.Loading -> CircularProgressIndicator(color = ElectricPurple)
                    is UiState.Error -> ErrorNoticeCard(tState.message)
                    is UiState.Success -> {
                        if (tState.data.isEmpty()) {
                            Text("No saved conversations yet.", color = MutedSlate, style = MaterialTheme.typography.bodySmall)
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.height(320.dp)
                            ) {
                                items(tState.data, key = { it.id }) { thread ->
                                    val isActive = thread.id == activeThreadId
                                    Surface(
                                        color = if (isActive) DeepPurpleContainer else DeepIndigoSurface,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.selectThread(thread.id)
                                                showHistorySheet = false
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = thread.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = thread.lastMessagePreview.ifBlank { "${thread.messageCount} messages" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MutedSlate,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(onClick = { viewModel.deleteThread(thread.id) }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete thread", tint = MutedSlate)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessageDoc,
    onSpeak: () -> Unit,
    onSaveProject: () -> Unit,
    onShare: () -> Unit
) {
    val isModel = message.role == "MODEL"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isModel) Arrangement.Start else Arrangement.End
    ) {
        Surface(
            color = if (isModel) DeepIndigoSurface else DeepPurpleContainer,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isModel) 4.dp else 18.dp,
                bottomEnd = if (isModel) 18.dp else 4.dp
            ),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .border(
                    1.dp,
                    if (isModel) StudioBorder else ElectricPurple.copy(alpha = 0.6f),
                    RoundedCornerShape(18.dp)
                )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = if (isModel) "Hausa AI" else "You${if (message.imageIncluded) " + Photo" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isModel) CyberBlue else BrightViolet,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
                if (isModel) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onSpeak, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = "Speak reply", tint = CyberBlue, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onSaveProject, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.BookmarkAdd, contentDescription = "Save to Projects", tint = BrightViolet, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onShare, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.Share, contentDescription = "Share reply", tint = MutedSlate, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
