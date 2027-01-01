package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.ConnectionStatus
import com.example.data.ai.ElevenLabsStatus
import com.example.data.ai.ElevenLabsVoice
import com.example.data.local.MemoryItemEntity
import com.example.data.preferences.AiModelOption
import com.example.data.preferences.ChatLanguage
import com.example.data.preferences.DevoraSettings
import com.example.data.preferences.ElevenLabsModelOption
import com.example.data.preferences.VoiceLanguage
import com.example.voice.VoiceEngine
import com.example.voice.VoicePlaybackState
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.GlassBorderLight
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber

private const val GOOGLE_AI_STUDIO_API_KEY_URL = "https://aistudio.google.com/apikey"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: DevoraSettings,
    connectionStatus: ConnectionStatus,
    elevenLabsStatus: ElevenLabsStatus,
    elevenLabsVoices: List<ElevenLabsVoice>,
    isLoadingVoices: Boolean,
    isPreviewingVoice: Boolean,
    playbackState: VoicePlaybackState,
    activeVoiceEngine: VoiceEngine,
    memories: List<MemoryItemEntity>,
    onSelectModel: (AiModelOption) -> Unit,
    onSaveCustomModelId: (String) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onSaveSystemPrompt: (String) -> Unit,
    onResetSystemPrompt: () -> Unit,
    onSelectChatLanguage: (ChatLanguage) -> Unit,
    onSelectVoiceLanguage: (VoiceLanguage) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onPauseOrResumeVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onSaveElevenLabsKey: (String) -> Unit,
    onTestElevenLabsConnection: (String?) -> Unit,
    onLoadElevenLabsVoices: (String?) -> Unit,
    onSelectElevenLabsVoice: (ElevenLabsVoice) -> Unit,
    onSelectElevenLabsModel: (ElevenLabsModelOption) -> Unit,
    onPreviewElevenLabsVoice: (String?) -> Unit,
    onTestConnection: (String?) -> Unit,
    onToggleMemory: (Boolean) -> Unit,
    onAddMemory: (String) -> Unit,
    onUpdateMemory: (MemoryItemEntity, String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearAllMemories: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var apiKeyDraft by remember { mutableStateOf(settings.geminiApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var showDeleteKeyConfirm by remember { mutableStateOf(false) }
    var customModelDraft by remember { mutableStateOf(settings.customModelId) }
    var promptDraft by remember { mutableStateOf(settings.systemPrompt) }

    LaunchedEffect(settings.geminiApiKey) {
        apiKeyDraft = settings.geminiApiKey
    }
    LaunchedEffect(settings.customModelId) {
        customModelDraft = settings.customModelId
    }
    LaunchedEffect(settings.systemPrompt) {
        promptDraft = settings.systemPrompt
    }

    if (showDeleteKeyConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteKeyConfirm = false },
            containerColor = NavyElevated,
            titleContentColor = CrispWhite,
            textContentColor = MutedSlate,
            title = { Text("Delete Saved API Key?") },
            text = { Text("This removes your encrypted Gemini API key from this device. Chats won't connect until you save a key again.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteKeyConfirm = false
                        apiKeyDraft = ""
                        onSaveApiKey("")
                    },
                    modifier = Modifier.testTag("confirm_delete_api_key_button")
                ) {
                    Text("Delete", color = ErrorCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteKeyConfirm = false }) {
                    Text("Cancel", color = NeonCyan)
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = CrispWhite
                )
                Text(
                    text = "Personal Gemini API key, model selection, memory & privacy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }

            // Personal Gemini API Key & Connection Test
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = NeonCyan
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Gemini API Key",
                                style = MaterialTheme.typography.titleLarge,
                                color = CrispWhite
                            )
                        }

                        val (badgeText, badgeColor) = when {
                            connectionStatus is ConnectionStatus.Testing -> "Testing..." to WarningAmber
                            connectionStatus is ConnectionStatus.Connected -> "Connected" to SuccessMint
                            connectionStatus is ConnectionStatus.Error -> "Issue Detected" to ErrorCoral
                            !settings.hasApiKey -> "Key Needed" to WarningAmber
                            else -> "Encrypted" to NeonCyan
                        }
                        Surface(
                            color = badgeColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrispWhite
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Devora AI has no login and no developer API key. Your device connects directly to Google Gemini API over HTTPS using your own personal key, encrypted locally with Android Keystore (AES-256-GCM).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = { openExternalUrl(context, GOOGLE_AI_STUDIO_API_KEY_URL, onShowMessage) },
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("get_api_key_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Get Your Free Gemini API Key", color = NeonCyan)
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Note: Google may ask you to sign in on aistudio.google.com to create your key — this is NOT an in-app Gmail login. You manage your own Google API quota & billing. Keep your key private; no client-only app can guarantee 100% protection on a rooted or debugged device.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        label = { Text("Paste Your Personal Gemini API Key", color = MutedSlate) },
                        placeholder = { Text("AIza...", color = MutedSlate) },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showApiKey = !showApiKey },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showApiKey) "Hide API Key" else "Show API Key",
                                    tint = MutedSlate
                                )
                            }
                        },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = GlassBorderLight,
                            focusedContainerColor = NavyElevated,
                            unfocusedContainerColor = NavyElevated,
                            focusedTextColor = CrispWhite,
                            unfocusedTextColor = CrispWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_api_key_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onSaveApiKey(apiKeyDraft) },
                            enabled = apiKeyDraft.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_api_key_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = null,
                                tint = ObsidianVoid,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (settings.hasApiKey) "Replace API Key" else "Save API Key",
                                color = ObsidianVoid
                            )
                        }

                        if (settings.hasApiKey) {
                            OutlinedButton(
                                onClick = { showDeleteKeyConfirm = true },
                                border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("delete_api_key_button")
                            ) {
                                Text("Delete", color = ErrorCoral)
                            }
                        }
                    }

                    if (connectionStatus is ConnectionStatus.Connected) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SuccessMint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (connectionStatus.latencyMs > 0L) {
                                    "${connectionStatus.modelName} connected (${connectionStatus.latencyMs}ms)"
                                } else {
                                    "${connectionStatus.modelName} active"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = SuccessMint
                            )
                        }
                    } else if (connectionStatus is ConnectionStatus.Error) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = connectionStatus.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorCoral
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { onTestConnection(apiKeyDraft) },
                        enabled = connectionStatus !is ConnectionStatus.Testing,
                        colors = ButtonDefaults.buttonColors(containerColor = NavyElevated),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_connection_button")
                    ) {
                        if (connectionStatus is ConnectionStatus.Testing) {
                            CircularProgressIndicator(
                                color = NeonCyan,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Testing Gemini API...", color = CrispWhite)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.NetworkCheck,
                                contentDescription = null,
                                tint = NeonCyan
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Test API Connection", color = CrispWhite)
                        }
                    }
                }
            }

            // Model Selection
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = SoftLavender
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Gemini Model Selection",
                            style = MaterialTheme.typography.titleLarge,
                            color = CrispWhite
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        color = NeonCyan.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("active_model_banner")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = "ACTIVE MODEL",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                            Text(
                                text = "${settings.effectiveModelDisplayName} (${settings.effectiveModelId})",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = CrispWhite
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    AiModelOption.entries.forEach { option ->
                        val selected = settings.customModelId.isBlank() && settings.selectedModel == option
                        Surface(
                            color = if (selected) NeonCyan.copy(alpha = 0.12f) else NavyElevated.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) NeonCyan.copy(alpha = 0.6f) else GlassBorderLight.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    customModelDraft = ""
                                    onSelectModel(option)
                                }
                                .testTag("model_option_${option.modelId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = {
                                        customModelDraft = ""
                                        onSelectModel(option)
                                    },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = NeonCyan,
                                        unselectedColor = MutedSlate
                                    )
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CrispWhite
                                    )
                                    Text(
                                        text = "${option.modelId} • ${option.subtitle}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSlate
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customModelDraft,
                            onValueChange = { customModelDraft = it },
                            label = { Text("Custom Model ID (Optional)", color = MutedSlate) },
                            placeholder = { Text("e.g. gemini-3.5-flash-lite", color = MutedSlate) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = GlassBorderLight,
                                focusedContainerColor = NavyElevated,
                                unfocusedContainerColor = NavyElevated,
                                focusedTextColor = CrispWhite,
                                unfocusedTextColor = CrispWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_model_input")
                        )
                        Button(
                            onClick = { onSaveCustomModelId(customModelDraft) },
                            colors = ButtonDefaults.buttonColors(containerColor = NavyElevated),
                            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("apply_custom_model_button")
                        ) {
                            Text("Apply", color = CrispWhite)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Devora never switches models silently. If a model is unavailable on your API key, you'll see an error and can choose another model here.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )
                }
            }

            // B. ElevenLabs API Settings (independent card)
            item {
                SettingsElevenLabsCard(
                    settings = settings,
                    status = elevenLabsStatus,
                    voices = elevenLabsVoices,
                    isLoadingVoices = isLoadingVoices,
                    isPreviewingVoice = isPreviewingVoice,
                    onSaveApiKey = onSaveElevenLabsKey,
                    onTestConnection = onTestElevenLabsConnection,
                    onLoadVoices = onLoadElevenLabsVoices,
                    onSelectVoice = onSelectElevenLabsVoice,
                    onSelectModel = onSelectElevenLabsModel,
                    onPreviewVoice = onPreviewElevenLabsVoice
                )
            }

            // C. Chat Language (independent card — default Hinglish)
            item {
                ChatLanguageCard(
                    selectedLanguage = settings.chatLanguage,
                    onSelectChatLanguage = onSelectChatLanguage
                )
            }

            // D. Voice Language (independent card — default Hindi)
            item {
                VoiceLanguageCard(
                    selectedVoiceLanguage = settings.voiceLanguage,
                    onSelectVoiceLanguage = onSelectVoiceLanguage
                )
            }

            // E. Voice Assistant Controls (independent card)
            item {
                VoiceAssistantCard(
                    settings = settings,
                    playbackState = playbackState,
                    activeVoiceEngine = activeVoiceEngine,
                    onToggleAutoSpeak = onToggleAutoSpeak,
                    onPauseOrResume = onPauseOrResumeVoice,
                    onStop = onStopVoice
                )
            }

            // System Prompt
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Devora System Prompt",
                            style = MaterialTheme.typography.titleLarge,
                            color = CrispWhite
                        )
                        TextButton(onClick = onResetSystemPrompt) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset", color = NeonCyan)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = promptDraft,
                        onValueChange = { promptDraft = it },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = GlassBorderLight,
                            focusedContainerColor = NavyElevated,
                            unfocusedContainerColor = NavyElevated,
                            focusedTextColor = CrispWhite,
                            unfocusedTextColor = CrispWhite
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onSaveSystemPrompt(promptDraft) },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Save Personality", color = ObsidianVoid)
                    }
                }
            }

            // Personal Memory System
            item {
                SettingsMemoryCard(
                    memoryEnabled = settings.memoryEnabled,
                    memories = memories,
                    onToggleMemory = onToggleMemory,
                    onAddMemory = onAddMemory,
                    onUpdateMemory = onUpdateMemory,
                    onDeleteMemory = onDeleteMemory,
                    onClearAllMemories = onClearAllMemories
                )
            }

            // Privacy Information
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_privacy_card"),
                    onClick = onOpenPrivacy
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = SuccessMint
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.privacy_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispWhite
                            )
                            Text(
                                text = stringResource(R.string.privacy_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MutedSlate
                        )
                    }
                }
            }

            // About Devora AI & Creator Identity
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Devora AI • Your Smart AI Companion",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Created & developed by Sanjit Kumar (Sanjit FXP) • Direct HTTPS connection to official Google Gemini API.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

private fun openExternalUrl(
    context: Context,
    url: String,
    onError: (String) -> Unit
) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onError("No browser found. Visit $url manually.")
    } catch (_: Exception) {
        onError("Unable to open browser. Visit $url manually.")
    }
}
