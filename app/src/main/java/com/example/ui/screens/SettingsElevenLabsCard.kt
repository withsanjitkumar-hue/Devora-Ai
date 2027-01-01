package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.ai.ElevenLabsStatus
import com.example.data.ai.ElevenLabsVoice
import com.example.data.preferences.DevoraSettings
import com.example.data.preferences.ElevenLabsModelOption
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
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsElevenLabsCard(
    settings: DevoraSettings,
    status: ElevenLabsStatus,
    voices: List<ElevenLabsVoice>,
    isLoadingVoices: Boolean,
    isPreviewingVoice: Boolean,
    onSaveApiKey: (String) -> Unit,
    onTestConnection: (String?) -> Unit,
    onLoadVoices: (String?) -> Unit,
    onSelectVoice: (ElevenLabsVoice) -> Unit,
    onSelectModel: (ElevenLabsModelOption) -> Unit,
    onPreviewVoice: (String?) -> Unit
) {
    var apiKeyDraft by remember { mutableStateOf(settings.elevenLabsApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(settings.elevenLabsApiKey) {
        apiKeyDraft = settings.elevenLabsApiKey
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = NavyElevated,
            titleContentColor = CrispWhite,
            textContentColor = MutedSlate,
            title = { Text("Delete ElevenLabs API Key?") },
            text = { Text("This removes your encrypted ElevenLabs key and selected voice from this device. Devora will fall back to Android Built-in TTS.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        apiKeyDraft = ""
                        onSaveApiKey("")
                    },
                    modifier = Modifier.testTag("confirm_delete_elevenlabs_key_button")
                ) {
                    Text("Delete", color = ErrorCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = NeonCyan)
                }
            }
        )
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    tint = NeonPurple
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ElevenLabs API Settings",
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite
                )
            }

            val (badgeText, badgeColor) = when {
                status is ElevenLabsStatus.Testing -> "Testing..." to WarningAmber
                status is ElevenLabsStatus.Connected -> "Connected" to SuccessMint
                status is ElevenLabsStatus.Error -> "Issue" to ErrorCoral
                settings.isElevenLabsReady -> "Ready" to SuccessMint
                settings.hasElevenLabsKey -> "Pick Voice" to WarningAmber
                else -> "Optional" to MutedSlate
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

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Optional: Enter your own ElevenLabs API key for realistic AI voices (stored encrypted with Android Keystore). Only text sent for voice generation is sent directly to api.elevenlabs.io. If not configured, Android Built-in TTS is used.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedSlate
        )

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = apiKeyDraft,
            onValueChange = { apiKeyDraft = it },
            label = { Text("Enter ElevenLabs API Key", color = MutedSlate) },
            placeholder = { Text("sk_...", color = MutedSlate) },
            singleLine = true,
            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(
                    onClick = { showApiKey = !showApiKey },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showApiKey) "Hide ElevenLabs API Key" else "Show ElevenLabs API Key",
                        tint = MutedSlate
                    )
                }
            },
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NeonPurple,
                unfocusedBorderColor = GlassBorderLight,
                focusedContainerColor = NavyElevated,
                unfocusedContainerColor = NavyElevated,
                focusedTextColor = CrispWhite,
                unfocusedTextColor = CrispWhite
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("elevenlabs_api_key_input")
        )

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onSaveApiKey(apiKeyDraft) },
                enabled = apiKeyDraft.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("save_elevenlabs_key_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    tint = CrispWhite,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (settings.hasElevenLabsKey) "Replace Key" else "Save Key",
                    color = CrispWhite
                )
            }

            if (settings.hasElevenLabsKey) {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("delete_elevenlabs_key_button")
                ) {
                    Text("Delete", color = ErrorCoral)
                }
            }
        }

        if (status is ElevenLabsStatus.Connected) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = SuccessMint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (status.latencyMs > 0L) {
                        "Connected • ${status.voiceCount} voices available (${status.latencyMs}ms)"
                    } else {
                        "Loaded ${status.voiceCount} voices from ElevenLabs"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = SuccessMint
                )
            }
        } else if (status is ElevenLabsStatus.Error) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = status.message,
                style = MaterialTheme.typography.bodySmall,
                color = ErrorCoral
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onTestConnection(apiKeyDraft) },
                enabled = status !is ElevenLabsStatus.Testing && (apiKeyDraft.isNotBlank() || settings.hasElevenLabsKey),
                colors = ButtonDefaults.buttonColors(containerColor = NavyElevated),
                border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("test_elevenlabs_button")
            ) {
                if (status is ElevenLabsStatus.Testing) {
                    CircularProgressIndicator(
                        color = NeonPurple,
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Testing...", color = CrispWhite)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.NetworkCheck,
                        contentDescription = null,
                        tint = NeonPurple,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test", color = CrispWhite)
                }
            }

            OutlinedButton(
                onClick = { onLoadVoices(apiKeyDraft) },
                enabled = !isLoadingVoices && (apiKeyDraft.isNotBlank() || settings.hasElevenLabsKey),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("load_elevenlabs_voices_button")
            ) {
                if (isLoadingVoices) {
                    CircularProgressIndicator(
                        color = NeonCyan,
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("Select Voice", color = CrispWhite)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "ElevenLabs Model",
            style = MaterialTheme.typography.labelLarge,
            color = CrispWhite
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ElevenLabsModelOption.entries.forEach { model ->
                val selected = settings.elevenLabsModel == model
                Surface(
                    color = if (selected) NeonPurple.copy(alpha = 0.28f) else NavyElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) NeonCyan else GlassBorderLight.copy(alpha = 0.3f)
                    ),
                    onClick = { onSelectModel(model) },
                    modifier = Modifier.testTag("elevenlabs_model_${model.modelId}")
                ) {
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = CrispWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = settings.elevenLabsModel.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlate
        )

        if (settings.elevenLabsVoiceId.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = NeonCyan.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SELECTED VOICE",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                        Text(
                            text = settings.elevenLabsVoiceName.ifBlank { settings.elevenLabsVoiceId },
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrispWhite
                        )
                    }
                    Button(
                        onClick = { onPreviewVoice(apiKeyDraft) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPreviewingVoice) ErrorCoral else NeonCyan
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("preview_voice_button")
                    ) {
                        Icon(
                            imageVector = if (isPreviewingVoice) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = ObsidianVoid,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isPreviewingVoice) "Stop" else "Preview",
                            color = ObsidianVoid
                        )
                    }
                }
            }
        }

        if (voices.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Available Voices (${voices.size})",
                style = MaterialTheme.typography.labelLarge,
                color = CrispWhite
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                voices.take(25).forEach { voice ->
                    val selected = settings.elevenLabsVoiceId == voice.voiceId
                    Surface(
                        color = if (selected) NeonPurple.copy(alpha = 0.22f) else NavyElevated.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) NeonCyan else GlassBorderLight.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectVoice(voice) }
                            .testTag("voice_option_${voice.voiceId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectVoice(voice) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = NeonCyan,
                                    unselectedColor = MutedSlate
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = voice.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CrispWhite
                                )
                                val meta = listOf(voice.category, voice.accent, voice.description)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSlate
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
