package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.data.preferences.DevoraSettings
import com.example.ui.components.DevoraAvatar
import com.example.ui.components.DevoraBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.MarkdownMessageContent
import com.example.ui.components.TypingWaveIndicator
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.GlassBorderLight
import com.example.ui.theme.GlassTint
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.WarningAmber
import com.example.voice.VoiceEngine
import com.example.voice.VoicePlaybackState

@Composable
fun ChatScreen(
    activeSessionId: String,
    messages: List<ChatMessageEntity>,
    settings: DevoraSettings,
    activeMode: String,
    chatInput: String,
    pendingImageUri: String?,
    isGenerating: Boolean,
    streamingText: String,
    chatError: String?,
    isListening: Boolean,
    voicePartialText: String,
    voiceError: String?,
    voiceNotice: String?,
    speakingMessageId: String?,
    playbackState: VoicePlaybackState,
    activeVoiceEngine: VoiceEngine,
    onBack: () -> Unit,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onQuickPrompt: (String) -> Unit,
    onStopGenerating: () -> Unit,
    onNewChat: () -> Unit,
    onClearChat: () -> Unit,
    onExportChat: () -> Unit,
    onPickImage: (Uri) -> Unit,
    onClearPendingImage: () -> Unit,
    onToggleMic: () -> Unit,
    onClearVoiceError: () -> Unit,
    onRegenerateMessage: (ChatMessageEntity) -> Unit,
    onEditUserMessage: (ChatMessageEntity, String) -> Unit,
    onSpeakMessage: (String, String) -> Unit,
    onPauseOrResumeVoice: () -> Unit,
    onStopVoicePlayback: () -> Unit,
    onSaveMemory: (String) -> Unit,
    onNotifyCopied: () -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var showClearDialog by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<ChatMessageEntity?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var permissionDeniedNotice by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickImage(uri)
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNotice = false
            onToggleMic()
        } else {
            permissionDeniedNotice = true
        }
    }

    fun handleMicClick() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            permissionDeniedNotice = false
            onToggleMic()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(activeSessionId) {
        listState.scrollToItem(0)
    }

    LaunchedEffect(activeSessionId, messages.size, streamingText.length, isGenerating) {
        val total = messages.size + if (isGenerating) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    DevoraBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                // Top Bar
                Surface(
                    color = DeepNavy.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, GlassBorderLight.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = CrispWhite
                            )
                        }

                        DevoraAvatar(size = 34.dp)
                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Devora AI",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${settings.effectiveModelDisplayName} • $activeMode",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = onNewChat,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("new_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.new_chat),
                                tint = NeonCyan
                            )
                        }

                        if (messages.isNotEmpty()) {
                            IconButton(
                                onClick = onExportChat,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("export_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.export_chat),
                                    tint = CrispWhite
                                )
                            }

                            IconButton(
                                onClick = { showClearDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = stringResource(R.string.clear_chat),
                                    tint = ErrorCoral
                                )
                            }
                        }
                    }
                }

                // Welcome & Suggested Prompts sit SEPARATELY from actual conversation messages.
                if (messages.isEmpty() && !isGenerating) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        ChatEmptyState(
                            activeMode = activeMode,
                            chatLanguageLabel = settings.chatLanguage.label,
                            voiceLanguageLabel = settings.voiceLanguage.label,
                            hasApiKey = settings.hasApiKey,
                            onOpenSettings = onOpenSettings,
                            onQuickPrompt = onQuickPrompt
                        )
                    }
                } else {
                    // Messages List (strictly contains only persisted/streaming messages for activeSessionId)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("chat_messages_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(messages, key = { "${activeSessionId}_${it.id}" }) { msg ->
                            if (msg.role == "user") {
                                UserMessageBubble(
                                    message = msg,
                                    onEdit = {
                                        editingMessage = msg
                                        editDraft = msg.text
                                    }
                                )
                            } else {
                                AiMessageBubble(
                                    message = msg,
                                    isActiveVoiceMsg = speakingMessageId == msg.id,
                                    playbackState = if (speakingMessageId == msg.id) playbackState else VoicePlaybackState.IDLE,
                                    onCopy = {
                                        clipboard.setText(AnnotatedString(msg.text))
                                        onNotifyCopied()
                                    },
                                    onSpeak = { onSpeakMessage(msg.id, msg.text) },
                                    onPauseOrResume = onPauseOrResumeVoice,
                                    onStopVoice = onStopVoicePlayback,
                                    onRegenerate = { onRegenerateMessage(msg) },
                                    onSaveMemory = { onSaveMemory(msg.text) }
                                )
                            }
                        }

                        if (isGenerating) {
                            item(key = "${activeSessionId}_streaming_bubble") {
                                StreamingAiBubble(streamingText = streamingText)
                            }
                        }
                    }
                }

                // Active Voice Playback Bar (Play / Pause / Stop + clear engine label)
                AnimatedVisibility(visible = playbackState != VoicePlaybackState.IDLE && speakingMessageId != null) {
                    Surface(
                        color = NavyElevated.copy(alpha = 0.94f),
                        border = BorderStroke(
                            1.dp,
                            if (activeVoiceEngine == VoiceEngine.ELEVENLABS) NeonPurple.copy(alpha = 0.65f) else WarningAmber.copy(alpha = 0.55f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("active_voice_playback_bar")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = if (activeVoiceEngine == VoiceEngine.ELEVENLABS) NeonCyan else WarningAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeVoiceEngine.displayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (activeVoiceEngine == VoiceEngine.ELEVENLABS) NeonCyan else WarningAmber
                                )
                                Text(
                                    text = when (playbackState) {
                                        VoicePlaybackState.LOADING -> "Generating ${settings.voiceLanguage.label} audio..."
                                        VoicePlaybackState.PLAYING -> "Speaking (${settings.voiceLanguage.label})..."
                                        VoicePlaybackState.PAUSED -> "Paused"
                                        VoicePlaybackState.IDLE -> ""
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrispWhite
                                )
                            }
                            if (playbackState == VoicePlaybackState.PLAYING || playbackState == VoicePlaybackState.PAUSED) {
                                IconButton(
                                    onClick = onPauseOrResumeVoice,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("voice_bar_pause_resume_button")
                                ) {
                                    Icon(
                                        imageVector = if (playbackState == VoicePlaybackState.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        contentDescription = if (playbackState == VoicePlaybackState.PAUSED) "Resume voice" else "Pause voice",
                                        tint = NeonCyan
                                    )
                                }
                            }
                            IconButton(
                                onClick = onStopVoicePlayback,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("voice_bar_stop_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Stop voice",
                                    tint = ErrorCoral
                                )
                            }
                        }
                    }
                }

                // Voice Listening Banner
                AnimatedVisibility(visible = isListening) {
                    Surface(
                        color = ElectricBlue.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = NeonCyan
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = voicePartialText.ifBlank { "Listening (${settings.voiceLanguage.label})..." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrispWhite,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onToggleMic) {
                                Text("Stop", color = NeonCyan)
                            }
                        }
                    }
                }

                val activeBannerError = chatError ?: voiceError ?: voiceNotice ?: if (permissionDeniedNotice) {
                    "Microphone permission denied. Enable it in system settings to use Voice Input."
                } else null

                AnimatedVisibility(visible = activeBannerError != null) {
                    Surface(
                        color = ErrorCoral.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = ErrorCoral,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = activeBannerError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = CrispWhite,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    onClearVoiceError()
                                    permissionDeniedNotice = false
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss error",
                                    tint = CrispWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Pending Image Preview
                AnimatedVisibility(visible = pendingImageUri != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            AsyncImage(
                                model = pendingImageUri,
                                contentDescription = "Attached image preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, NeonCyan.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            )
                            Surface(
                                color = ObsidianVoid.copy(alpha = 0.85f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(22.dp)
                                    .clickable(onClick = onClearPendingImage)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove image",
                                    tint = CrispWhite,
                                    modifier = Modifier.padding(3.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Image attached for Vision AI",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonCyan
                        )
                    }
                }

                // Composer Input Bar
                Surface(
                    color = DeepNavy.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, GlassBorderLight.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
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
                                .minimumInteractiveComponentSize()
                                .testTag("pick_image_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = stringResource(R.string.cd_pick_image),
                                tint = SoftLavender
                            )
                        }

                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = onInputChange,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.chat_placeholder),
                                    color = MutedSlate
                                )
                            },
                            maxLines = 5,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { if (!isGenerating) onSend() }),
                            shape = RoundedCornerShape(22.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan.copy(alpha = 0.7f),
                                unfocusedBorderColor = GlassBorderLight.copy(alpha = 0.35f),
                                focusedContainerColor = GlassTint,
                                unfocusedContainerColor = GlassTint,
                                focusedTextColor = CrispWhite,
                                unfocusedTextColor = CrispWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("chat_input")
                        )

                        IconButton(
                            onClick = ::handleMicClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(
                                    if (isListening) NeonCyan.copy(alpha = 0.25f) else Color.Transparent
                                )
                                .testTag("mic_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.cd_voice_mic),
                                tint = if (isListening) NeonCyan else MutedSlate
                            )
                        }

                        val canSend = chatInput.isNotBlank() || pendingImageUri != null
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isGenerating) Brush.linearGradient(listOf(ErrorCoral, NeonPurple))
                                    else if (canSend) Brush.linearGradient(listOf(ElectricBlue, NeonPurple, NeonCyan))
                                    else Brush.linearGradient(listOf(NavyElevated, NavyElevated))
                                )
                                .clickable(enabled = isGenerating || canSend) {
                                    if (isGenerating) onStopGenerating() else onSend()
                                }
                                .testTag("send_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isGenerating) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                                contentDescription = if (isGenerating) "Stop generating" else stringResource(R.string.cd_send_message),
                                tint = if (isGenerating || canSend) CrispWhite else MutedSlate,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = DeepNavy,
            title = { Text("Clear conversation?", color = CrispWhite) },
            text = {
                Text(
                    "This removes all messages in the current chat from local history.",
                    color = MutedSlate
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearChat()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCoral)
                ) {
                    Text("Clear", color = ObsidianVoid)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = NeonCyan)
                }
            }
        )
    }

    if (editingMessage != null) {
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            containerColor = DeepNavy,
            title = { Text("Edit & resend message", color = CrispWhite) },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 6,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorderLight,
                        focusedTextColor = CrispWhite,
                        unfocusedTextColor = CrispWhite
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = editingMessage
                        editingMessage = null
                        if (target != null) {
                            onEditUserMessage(target, editDraft)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Text("Resend", color = ObsidianVoid)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text("Cancel", color = MutedSlate)
                }
            }
        )
    }
}

@Composable
private fun ChatEmptyState(
    activeMode: String,
    chatLanguageLabel: String,
    voiceLanguageLabel: String,
    hasApiKey: Boolean,
    onOpenSettings: () -> Unit,
    onQuickPrompt: (String) -> Unit
) {
    val suggestions = when (activeMode) {
        "CODE" -> listOf(
            "Write a debounced search function in Kotlin Coroutines",
            "Explain Big-O time complexity with quick examples"
        )
        "TRANSLATE" -> listOf(
            "Translate to natural Hindi: 'Consistency turns small steps into mastery.'",
            "Convert this Hinglish to formal English: 'Kal subah 10 baje meeting rakh lete hain.'"
        )
        "STUDY" -> listOf(
            "Create a 5-point study summary of Quantum Computing",
            "Quiz me with 3 questions on Data Structures"
        )
        "WRITING" -> listOf(
            "Write a compelling LinkedIn post about launching my new Android app",
            "Improve clarity and warmth of a thank-you note"
        )
        else -> listOf(
            "What can you help me build or learn today?",
            "Mujhe aaj ke liye ek smart productivity plan batao."
        )
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_welcome_card")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DevoraAvatar(size = 44.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "New Chat • $activeMode",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrispWhite
                )
                Text(
                    text = "Chat: $chatLanguageLabel • Voice: $voiceLanguageLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Suggested prompts below start in this new chat and are not saved as previous messages.",
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlate
        )
        if (!hasApiKey) {
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onOpenSettings,
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Add Gemini API Key in Settings", color = ObsidianVoid)
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.forEach { prompt ->
                Surface(
                    color = NavyElevated.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.25f)),
                    onClick = { onQuickPrompt(prompt) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrispWhite,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun UserMessageBubble(
    message: ChatMessageEntity,
    onEdit: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier.weight(1f, fill = false),
            horizontalAlignment = Alignment.End
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                color = Color.Transparent,
                modifier = Modifier
                    .background(
                        brush = Brush.linearGradient(
                            listOf(ElectricBlue.copy(alpha = 0.42f), NeonPurple.copy(alpha = 0.42f))
                        ),
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    if (!message.imageUri.isNullOrBlank()) {
                        AsyncImage(
                            model = message.imageUri,
                            contentDescription = "User attached image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = CrispWhite
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.edit_message),
                    tint = MutedSlate,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Edit",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(NavyElevated)
                .border(1.dp, SoftLavender.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = stringResource(R.string.cd_user_avatar),
                tint = SoftLavender,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AiMessageBubble(
    message: ChatMessageEntity,
    isActiveVoiceMsg: Boolean,
    playbackState: VoicePlaybackState,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onPauseOrResume: () -> Unit,
    onStopVoice: () -> Unit,
    onRegenerate: () -> Unit,
    onSaveMemory: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        DevoraAvatar(size = 34.dp)
        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Surface(
                color = if (message.isError) ErrorCoral.copy(alpha = 0.16f) else GlassTint,
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                border = BorderStroke(
                    1.dp,
                    if (message.isError) ErrorCoral.copy(alpha = 0.55f) else GlassBorderLight
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    MarkdownMessageContent(
                        text = message.text,
                        textColor = CrispWhite,
                        onCopyCode = { onCopy() }
                    )
                    if (!message.modelUsed.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = message.modelUsed,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!message.isError) {
                    BubbleMiniAction(Icons.Rounded.ContentCopy, stringResource(R.string.copy_response), onCopy)
                    if (isActiveVoiceMsg && playbackState != VoicePlaybackState.IDLE) {
                        if (playbackState == VoicePlaybackState.PLAYING || playbackState == VoicePlaybackState.PAUSED) {
                            BubbleMiniAction(
                                icon = if (playbackState == VoicePlaybackState.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                label = if (playbackState == VoicePlaybackState.PAUSED) "Resume" else "Pause",
                                tint = NeonCyan,
                                onClick = onPauseOrResume
                            )
                        }
                        BubbleMiniAction(
                            icon = Icons.Rounded.Stop,
                            label = stringResource(R.string.stop_speaking),
                            tint = ErrorCoral,
                            onClick = onStopVoice
                        )
                    } else {
                        BubbleMiniAction(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            label = stringResource(R.string.speak_response),
                            tint = MutedSlate,
                            onClick = onSpeak
                        )
                    }
                    BubbleMiniAction(Icons.Rounded.BookmarkAdd, "Remember", onSaveMemory)
                }
                BubbleMiniAction(Icons.Rounded.Refresh, stringResource(R.string.regenerate_response), onRegenerate)
            }
        }
    }
}

@Composable
private fun StreamingAiBubble(streamingText: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        DevoraAvatar(size = 34.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            color = GlassTint,
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (streamingText.isBlank()) {
                    TypingWaveIndicator()
                } else {
                    MarkdownMessageContent(text = streamingText)
                }
            }
        }
    }
}

@Composable
private fun BubbleMiniAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MutedSlate
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}
