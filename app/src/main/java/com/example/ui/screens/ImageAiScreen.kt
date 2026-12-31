package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.ImageStudioState
import com.example.ui.components.DevoraBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.MarkdownMessageContent
import com.example.ui.components.NeonGradientButton
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.GlassBorderLight
import com.example.ui.theme.GlassTint
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SoftLavender

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageAiScreen(
    selectedImageUri: String?,
    studioState: ImageStudioState,
    onSelectImage: (Uri) -> Unit,
    onAnalyzeImage: (String) -> Unit,
    onGenerateImage: (String) -> Unit,
    onClearState: () -> Unit,
    onBack: () -> Unit,
    onNotifyCopied: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Vision Analysis, 1 = Create Image
    var visionPrompt by remember { mutableStateOf("Analyze this image and explain key details clearly.") }
    var imageGenPrompt by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onSelectImage(uri)
    }

    DevoraBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("image_ai_back")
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
                            text = "Devora Image AI",
                            style = MaterialTheme.typography.headlineSmall,
                            color = CrispWhite
                        )
                        Text(
                            text = "Multimodal Vision & Visual Studio",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonCyan
                        )
                    }
                }

                // Mode Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(GlassTint)
                        .border(1.dp, GlassBorderLight, RoundedCornerShape(18.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Vision Analysis", "Image Studio").forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (active) Brush.horizontalGradient(listOf(ElectricBlue, NeonPurple))
                                    else Brush.horizontalGradient(listOf(GlassTint.copy(alpha = 0f), GlassTint.copy(alpha = 0f)))
                                )
                                .clickable {
                                    selectedTab = idx
                                    onClearState()
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) CrispWhite else MutedSlate
                            )
                        }
                    }
                }

                if (selectedTab == 0) {
                    // Vision Analysis
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        if (selectedImageUri != null) {
                            AsyncImage(
                                model = selectedImageUri,
                                contentDescription = "Selected image for analysis",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 180.dp, max = 260.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Tap image to pick a different photo",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.UploadFile,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Tap to Upload Photo",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CrispWhite
                                )
                                Text(
                                    text = "Uses Android Photo Picker (zero storage permission)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSlate
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "Describe & Summarize",
                            "Extract Text (OCR)",
                            "Explain Code / Math",
                            "Translate to Hindi"
                        ).forEach { quickAction ->
                            Surface(
                                color = NavyElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f)),
                                onClick = {
                                    visionPrompt = when (quickAction) {
                                        "Extract Text (OCR)" -> "Extract all readable text from this image accurately, preserving structure."
                                        "Explain Code / Math" -> "Read any code, diagram, or math problem in this image and explain the solution step by step."
                                        "Translate to Hindi" -> "Read any text or scene in this image and explain/translate it into clear Hindi."
                                        else -> "Describe this image in rich detail and highlight anything important."
                                    }
                                    if (selectedImageUri != null) {
                                        onAnalyzeImage(visionPrompt)
                                    }
                                }
                            ) {
                                Text(
                                    text = quickAction,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrispWhite,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = visionPrompt,
                        onValueChange = { visionPrompt = it },
                        label = { Text("Vision Question", color = MutedSlate) },
                        maxLines = 4,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = GlassBorderLight,
                            focusedContainerColor = GlassTint,
                            unfocusedContainerColor = GlassTint,
                            focusedTextColor = CrispWhite,
                            unfocusedTextColor = CrispWhite
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    NeonGradientButton(
                        text = if (studioState is ImageStudioState.Loading) "Analyzing..." else "Analyze Image",
                        onClick = { onAnalyzeImage(visionPrompt) },
                        enabled = selectedImageUri != null && studioState !is ImageStudioState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analyze_image_button"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ImageSearch,
                                contentDescription = null,
                                tint = CrispWhite
                            )
                        }
                    )
                } else {
                    // Image Studio (Gemini 2.5 Flash Image over HTTPS)
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "AI Image Studio (Gemini 2.5 Flash Image)",
                            style = MaterialTheme.typography.titleMedium,
                            color = SoftLavender
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Generate futuristic artwork, wallpapers, or concepts directly via the Google Gemini API.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = imageGenPrompt,
                            onValueChange = { imageGenPrompt = it },
                            placeholder = { Text("e.g. A glowing cyberpunk city skyline under aurora lights", color = MutedSlate) },
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonPurple,
                                unfocusedBorderColor = GlassBorderLight,
                                focusedContainerColor = NavyElevated,
                                unfocusedContainerColor = NavyElevated,
                                focusedTextColor = CrispWhite,
                                unfocusedTextColor = CrispWhite
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    NeonGradientButton(
                        text = if (studioState is ImageStudioState.Loading) "Generating (30-60s)..." else "Generate Artwork",
                        onClick = { onGenerateImage(imageGenPrompt) },
                        enabled = imageGenPrompt.isNotBlank() && studioState !is ImageStudioState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_artwork_button"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = CrispWhite
                            )
                        }
                    )
                }

                // Studio Output
                when (val state = studioState) {
                    is ImageStudioState.Loading -> {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(26.dp))
                                Text(
                                    text = if (selectedTab == 0) "Reading visual details with Gemini..." else "Synthesizing image (may take 30-60s)...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CrispWhite
                                )
                            }
                        }
                    }

                    is ImageStudioState.VisionStreaming -> {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            MarkdownMessageContent(text = state.text)
                        }
                    }

                    is ImageStudioState.VisionResult -> {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Vision Result • ${state.modelUsed}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(state.text))
                                        onNotifyCopied()
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy result",
                                        tint = CrispWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            MarkdownMessageContent(text = state.text)
                        }
                    }

                    is ImageStudioState.GeneratedBitmap -> {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Image(
                                bitmap = state.bitmap.asImageBitmap(),
                                contentDescription = state.prompt,
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                    }

                    is ImageStudioState.Error -> {
                        Surface(
                            color = ErrorCoral.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = ErrorCoral
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CrispWhite
                                )
                            }
                        }
                    }

                    is ImageStudioState.Idle -> Unit
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
