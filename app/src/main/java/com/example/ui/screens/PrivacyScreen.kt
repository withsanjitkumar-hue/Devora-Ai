package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber

private enum class PrivacyDeleteAction {
    CHAT_HISTORY,
    MEMORIES,
    API_KEY,
    ELEVENLABS_KEY
}

@Composable
fun PrivacyScreen(
    sessionCount: Int,
    memoryCount: Int,
    hasApiKey: Boolean,
    hasElevenLabsKey: Boolean,
    onClearChatHistory: () -> Unit,
    onClearAllMemories: () -> Unit,
    onDeleteApiKey: () -> Unit,
    onDeleteElevenLabsKey: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDelete by remember { mutableStateOf<PrivacyDeleteAction?>(null) }
    BackHandler(onBack = onBack)

    pendingDelete?.let { action ->
        val (title, body, confirmLabel) = when (action) {
            PrivacyDeleteAction.CHAT_HISTORY -> Triple(
                "Delete All Chat History?",
                "This permanently deletes all $sessionCount saved conversations and attached images from this device.",
                "Delete Chats"
            )
            PrivacyDeleteAction.MEMORIES -> Triple(
                "Clear All Memory?",
                "This permanently deletes all $memoryCount saved memory items from this device.",
                "Clear Memory"
            )
            PrivacyDeleteAction.API_KEY -> Triple(
                "Delete Gemini API Key?",
                "This removes your encrypted personal Gemini API key from this device. You can add it again later in Settings.",
                "Delete Key"
            )
            PrivacyDeleteAction.ELEVENLABS_KEY -> Triple(
                "Delete ElevenLabs API Key?",
                "This removes your encrypted ElevenLabs key and selected voice from this device. Android Built-in TTS will be used as fallback.",
                "Delete Key"
            )
        }
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = NavyElevated,
            titleContentColor = CrispWhite,
            textContentColor = MutedSlate,
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (action) {
                            PrivacyDeleteAction.CHAT_HISTORY -> onClearChatHistory()
                            PrivacyDeleteAction.MEMORIES -> onClearAllMemories()
                            PrivacyDeleteAction.API_KEY -> onDeleteApiKey()
                            PrivacyDeleteAction.ELEVENLABS_KEY -> onDeleteElevenLabsKey()
                        }
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("privacy_confirm_delete_button")
                ) {
                    Text(confirmLabel, color = ErrorCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("privacy_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = CrispWhite
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.privacy_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = CrispWhite
                        )
                        Text(
                            text = "How Devora AI handles your data on this device",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                    }
                }
            }

            item {
                PrivacySectionCard(
                    icon = Icons.Rounded.PhoneAndroid,
                    tint = SuccessMint,
                    title = "1. What stays on your device",
                    body = "• Your personal Gemini API key is encrypted with Android Keystore (AES-256-GCM) and kept in private app storage.\n" +
                        "• All chat conversations, picked image copies, saved memories, and preferences stay locally on your phone.\n" +
                        "• Android cloud backup and device-to-device transfer are disabled (allowBackup=false)."
                )
            }

            item {
                PrivacySectionCard(
                    icon = Icons.Rounded.CloudUpload,
                    tint = NeonCyan,
                    title = "2. Network destinations & what is sent",
                    body = "• Google Gemini API (https://generativelanguage.googleapis.com): When you send a chat message or analyze an image, your prompt, recent messages in that conversation, any attached image, and your personal Gemini key (x-goog-api-key header) are sent directly to Google. Saved memories are included ONLY when Personal Memory is ON.\n" +
                        "• ElevenLabs API (https://api.elevenlabs.io — optional): Only when you enter your own ElevenLabs key and play or preview speech, ONLY the text required for voice generation is sent with your xi-api-key header. Chat history, personal memory, and your Gemini key are NOT sent to ElevenLabs.\n" +
                        "• Device Voice Services: Voice input uses Android Speech Recognition; fallback speech output uses Android Built-in TTS."
                )
            }

            item {
                PrivacySectionCard(
                    icon = Icons.Rounded.Shield,
                    tint = SoftLavender,
                    title = "3. What the developer can access",
                    body = "• Nothing. Devora AI has no developer server, no backend database, no login or account system, and no Firebase/cloud sync.\n" +
                        "• Sanjit Kumar (Sanjit FXP) cannot see your API key, chats, images, or memories."
                )
            }

            item {
                PrivacySectionCard(
                    icon = Icons.Rounded.Block,
                    tint = WarningAmber,
                    title = "4. Analytics, ads & tracking",
                    body = "• No analytics SDKs.\n" +
                        "• No crash-reporting or telemetry uploads.\n" +
                        "• No advertising SDKs or tracking identifiers.\n" +
                        "• No background data uploads."
                )
            }

            item {
                PrivacySectionCard(
                    icon = Icons.Rounded.Key,
                    tint = WarningAmber,
                    title = "API key security note",
                    body = "• Encrypting your API key with Android Keystore protects it from plain-text inspection and backups. However, because this app connects directly from your device to Google's API, no client-only app can guarantee 100% protection against a rooted device or debugger inspecting memory while requests run.\n" +
                        "• Always keep your key private, review quota/billing in Google AI Studio, and revoke/regenerate your key if you suspect exposure."
                )
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            tint = ErrorCoral
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "5. Delete your local data",
                            style = MaterialTheme.typography.titleMedium,
                            color = CrispWhite
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "You can delete any stored data at any time below, or uninstall Devora AI to remove all local app storage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = { pendingDelete = PrivacyDeleteAction.CHAT_HISTORY },
                        enabled = sessionCount > 0,
                        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = if (sessionCount > 0) 0.6f else 0.25f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("privacy_clear_chats_button")
                    ) {
                        Text(
                            text = "Clear All Chat History ($sessionCount)",
                            color = if (sessionCount > 0) ErrorCoral else MutedSlate
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { pendingDelete = PrivacyDeleteAction.MEMORIES },
                        enabled = memoryCount > 0,
                        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = if (memoryCount > 0) 0.6f else 0.25f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("privacy_clear_memories_button")
                    ) {
                        Text(
                            text = "Clear All Memory ($memoryCount)",
                            color = if (memoryCount > 0) ErrorCoral else MutedSlate
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { pendingDelete = PrivacyDeleteAction.API_KEY },
                        enabled = hasApiKey,
                        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = if (hasApiKey) 0.6f else 0.25f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("privacy_delete_key_button")
                    ) {
                        Text(
                            text = if (hasApiKey) "Delete Saved Gemini API Key" else "No Gemini API Key Saved",
                            color = if (hasApiKey) ErrorCoral else MutedSlate
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { pendingDelete = PrivacyDeleteAction.ELEVENLABS_KEY },
                        enabled = hasElevenLabsKey,
                        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = if (hasElevenLabsKey) 0.6f else 0.25f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("privacy_delete_elevenlabs_key_button")
                    ) {
                        Text(
                            text = if (hasElevenLabsKey) "Delete Saved ElevenLabs API Key" else "No ElevenLabs API Key Saved",
                            color = if (hasElevenLabsKey) ErrorCoral else MutedSlate
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun PrivacySectionCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    body: String
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = CrispWhite
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MutedSlate
        )
    }
}
