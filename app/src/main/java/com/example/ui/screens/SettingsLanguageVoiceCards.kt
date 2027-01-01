package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.preferences.ChatLanguage
import com.example.data.preferences.DevoraSettings
import com.example.data.preferences.VoiceLanguage
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.GlassBorderLight
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import com.example.voice.VoiceEngine
import com.example.voice.VoicePlaybackState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatLanguageCard(
    selectedLanguage: ChatLanguage,
    onSelectChatLanguage: (ChatLanguage) -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = null,
                tint = NeonCyan
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Chat Language",
                style = MaterialTheme.typography.titleLarge,
                color = CrispWhite
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Controls the language Devora AI writes in chat replies (independent from Voice Language).",
            style = MaterialTheme.typography.bodySmall,
            color = MutedSlate
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChatLanguage.entries.forEach { lang ->
                val selected = selectedLanguage == lang
                Surface(
                    color = if (selected) NeonCyan.copy(alpha = 0.2f) else NavyElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) NeonCyan else GlassBorderLight.copy(alpha = 0.3f)
                    ),
                    onClick = { onSelectChatLanguage(lang) },
                    modifier = Modifier.testTag("chat_lang_${lang.code.lowercase()}")
                ) {
                    Text(
                        text = lang.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = CrispWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = selectedLanguage.hint,
            style = MaterialTheme.typography.bodySmall,
            color = MutedSlate
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceLanguageCard(
    selectedVoiceLanguage: VoiceLanguage,
    onSelectVoiceLanguage: (VoiceLanguage) -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = SoftLavender
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Voice Language",
                style = MaterialTheme.typography.titleLarge,
                color = CrispWhite
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Controls Speech Input & Voice Output independently. Changing this does not change Chat Language.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedSlate
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VoiceLanguage.entries.forEach { lang ->
                val selected = selectedVoiceLanguage == lang
                Surface(
                    color = if (selected) NeonPurple.copy(alpha = 0.28f) else NavyElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) SoftLavender else GlassBorderLight.copy(alpha = 0.3f)
                    ),
                    onClick = { onSelectVoiceLanguage(lang) },
                    modifier = Modifier.testTag("voice_lang_${lang.code.lowercase()}")
                ) {
                    Text(
                        text = lang.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = CrispWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = selectedVoiceLanguage.hint,
            style = MaterialTheme.typography.bodySmall,
            color = MutedSlate
        )
    }
}

@Composable
fun VoiceAssistantCard(
    settings: DevoraSettings,
    playbackState: VoicePlaybackState,
    activeVoiceEngine: VoiceEngine,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onPauseOrResume: () -> Unit,
    onStop: () -> Unit
) {
    val configuredEngineText = if (settings.isElevenLabsReady) {
        "ElevenLabs TTS (${settings.elevenLabsVoiceName.ifBlank { "Selected Voice" }})"
    } else {
        "Android Built-in TTS (Fallback)"
    }
    val engineTint = if (settings.isElevenLabsReady) SuccessMint else WarningAmber

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = null,
                tint = NeonCyan
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Voice Assistant",
                style = MaterialTheme.typography.titleLarge,
                color = CrispWhite
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            color = engineTint.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, engineTint.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("active_voice_engine_banner")
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    text = "ACTIVE VOICE ENGINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = engineTint
                )
                Text(
                    text = if (playbackState != VoicePlaybackState.IDLE && activeVoiceEngine != VoiceEngine.NONE) {
                        "${activeVoiceEngine.displayLabel} (Now active)"
                    } else {
                        configuredEngineText
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = CrispWhite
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
                Text(
                    text = "Auto-Speak AI Replies",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrispWhite
                )
                Text(
                    text = "Automatically read completed replies aloud using ${settings.voiceLanguage.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }
            Switch(
                checked = settings.autoSpeakResponses,
                onCheckedChange = onToggleAutoSpeak,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianVoid,
                    checkedTrackColor = NeonCyan
                ),
                modifier = Modifier.testTag("auto_speak_switch")
            )
        }

        if (playbackState != VoicePlaybackState.IDLE) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = NavyElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (playbackState) {
                            VoicePlaybackState.LOADING -> "Generating audio..."
                            VoicePlaybackState.PLAYING -> "Playing..."
                            VoicePlaybackState.PAUSED -> "Paused"
                            VoicePlaybackState.IDLE -> ""
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = CrispWhite,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onPauseOrResume,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_voice_pause_resume_button")
                    ) {
                        Icon(
                            imageVector = if (playbackState == VoicePlaybackState.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (playbackState == VoicePlaybackState.PAUSED) "Resume" else "Pause",
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onStop,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_voice_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "Stop playback",
                            tint = ErrorCoral,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
