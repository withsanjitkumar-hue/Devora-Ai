package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MemoryItemEntity
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.GlassBorderLight
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianVoid

@Composable
fun SettingsMemoryCard(
    memoryEnabled: Boolean,
    memories: List<MemoryItemEntity>,
    onToggleMemory: (Boolean) -> Unit,
    onAddMemory: (String) -> Unit,
    onUpdateMemory: (MemoryItemEntity, String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearAllMemories: () -> Unit
) {
    var newMemoryDraft by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<MemoryItemEntity?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = NavyElevated,
            titleContentColor = CrispWhite,
            textContentColor = MutedSlate,
            title = { Text("Clear All Memory?") },
            text = { Text("This permanently deletes all ${memories.size} saved memory items from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAllMemories()
                    },
                    modifier = Modifier.testTag("confirm_clear_memory_button")
                ) {
                    Text("Clear All", color = ErrorCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = NeonCyan)
                }
            }
        )
    }

    editingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { editingItem = null },
            containerColor = NavyElevated,
            titleContentColor = CrispWhite,
            title = { Text("Edit Memory") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorderLight,
                        focusedContainerColor = ObsidianVoid,
                        unfocusedContainerColor = ObsidianVoid,
                        focusedTextColor = CrispWhite,
                        unfocusedTextColor = CrispWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_memory_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editDraft.isNotBlank()) {
                            onUpdateMemory(item, editDraft)
                        }
                        editingItem = null
                    },
                    modifier = Modifier.testTag("save_edited_memory_button")
                ) {
                    Text("Save", color = NeonCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) {
                    Text("Cancel", color = MutedSlate)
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
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = null,
                    tint = NeonCyan
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.memory_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite
                )
            }
            if (memories.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showClearConfirm = true },
                    border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("clear_memory_button")
                ) {
                    Text("Clear All", color = ErrorCoral, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (memoryEnabled) "Memory is ON" else "Memory is OFF",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrispWhite
                )
                Text(
                    text = if (memoryEnabled) {
                        "Relevant saved items stay on device and are shared with Gemini only during your chats."
                    } else {
                        "Paused — Devora won't save new memories or send saved items to Gemini."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }
            Switch(
                checked = memoryEnabled,
                onCheckedChange = onToggleMemory,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianVoid,
                    checkedTrackColor = NeonCyan
                ),
                modifier = Modifier.testTag("memory_enabled_switch")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newMemoryDraft,
                onValueChange = { newMemoryDraft = it },
                placeholder = { Text("Add preference (e.g. Prefer concise Kotlin)", color = MutedSlate) },
                singleLine = true,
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
                    .weight(1f)
                    .testTag("add_memory_input")
            )
            IconButton(
                onClick = {
                    if (newMemoryDraft.isNotBlank()) {
                        onAddMemory(newMemoryDraft)
                        newMemoryDraft = ""
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(NeonCyan)
                    .testTag("add_memory_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Save memory",
                    tint = ObsidianVoid
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        if (memories.isEmpty()) {
            Text(
                text = "No memories saved yet. Add a preference above or tap 'Remember' on any AI message.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                memories.forEach { item ->
                    Surface(
                        color = NavyElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GlassBorderLight.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonPurple
                                )
                                Text(
                                    text = item.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrispWhite
                                )
                            }
                            IconButton(
                                onClick = {
                                    editDraft = item.content
                                    editingItem = item
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit memory",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteMemory(item.id) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete memory",
                                    tint = ErrorCoral,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
