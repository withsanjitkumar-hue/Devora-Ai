package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.DevoraBackground
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageAiScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.GlassBorderLight
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianVoid
import kotlinx.coroutines.launch

object DevoraRoutes {
    const val WELCOME = "welcome"
    const val HOME = "home"
    const val CHAT = "chat"
    const val HISTORY = "history"
    const val IMAGE_AI = "image_ai"
    const val SETTINGS = "settings"
    const val PRIVACY = "privacy"
}

private data class BottomTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun DevoraApp(viewModel: DevoraViewModel = viewModel()) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
    val activeMode by viewModel.activeMode.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val chatInput by viewModel.chatInput.collectAsStateWithLifecycle()
    val pendingImageUri by viewModel.pendingImageUri.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()
    val elevenLabsStatus by viewModel.elevenLabsStatus.collectAsStateWithLifecycle()
    val elevenLabsVoices by viewModel.elevenLabsVoices.collectAsStateWithLifecycle()
    val isLoadingVoices by viewModel.isLoadingVoices.collectAsStateWithLifecycle()
    val imageStudioState by viewModel.imageStudioState.collectAsStateWithLifecycle()
    val selectedStudioImageUri by viewModel.selectedStudioImageUri.collectAsStateWithLifecycle()
    val toastEvent by viewModel.toastEvent.collectAsStateWithLifecycle()

    val isListening by viewModel.voiceManager.isListening.collectAsStateWithLifecycle()
    val voicePartialText by viewModel.voiceManager.partialText.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceManager.voiceError.collectAsStateWithLifecycle()
    val voiceNotice by viewModel.voiceManager.voiceNotice.collectAsStateWithLifecycle()
    val speakingMessageId by viewModel.voiceManager.speakingMessageId.collectAsStateWithLifecycle()
    val playbackState by viewModel.voiceManager.playbackState.collectAsStateWithLifecycle()
    val activeVoiceEngine by viewModel.voiceManager.activeVoiceEngine.collectAsStateWithLifecycle()
    val isPreviewingVoice by viewModel.voiceManager.isPreviewingVoice.collectAsStateWithLifecycle()

    LaunchedEffect(toastEvent) {
        val msg = toastEvent
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val tabs = remember {
        listOf(
            BottomTab(DevoraRoutes.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
            BottomTab(DevoraRoutes.CHAT, R.string.nav_chat, Icons.AutoMirrored.Rounded.Chat, Icons.AutoMirrored.Rounded.Chat, "nav_chat"),
            BottomTab(DevoraRoutes.HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
            BottomTab(DevoraRoutes.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
        )
    }

    val showMainChrome = currentRoute in setOf(
        DevoraRoutes.HOME,
        DevoraRoutes.HISTORY,
        DevoraRoutes.SETTINGS
    )

    fun navigateToTab(route: String) {
        if (route == DevoraRoutes.CHAT) {
            navController.navigate(DevoraRoutes.CHAT) {
                launchSingleTop = true
            }
            return
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (!settingsLoaded) {
        DevoraBackground {}
        return
    }

    val startDestination = remember {
        if (settings.hasCompletedWelcome) DevoraRoutes.HOME else DevoraRoutes.WELCOME
    }

    Scaffold(
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = NavyElevated,
                    contentColor = CrispWhite,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val useNavigationRail = maxWidth >= 600.dp && showMainChrome

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = DeepNavy.copy(alpha = 0.94f),
                        modifier = Modifier.statusBarsPadding().navigationBarsPadding()
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = NeonCyan,
                                    selectedTextColor = NeonCyan,
                                    unselectedIconColor = MutedSlate,
                                    unselectedTextColor = MutedSlate,
                                    indicatorColor = NeonCyan.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (showMainChrome && !useNavigationRail) {
                            Surface(
                                color = DeepNavy.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, GlassBorderLight.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                            ) {
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp,
                                    modifier = Modifier.navigationBarsPadding()
                                ) {
                                    tabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateToTab(tab.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.labelRes)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(tab.labelRes),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = NeonCyan,
                                                selectedTextColor = NeonCyan,
                                                unselectedIconColor = MutedSlate,
                                                unselectedTextColor = MutedSlate,
                                                indicatorColor = NeonCyan.copy(alpha = 0.16f)
                                            ),
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { contentPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = startDestination
                        ) {
                            composable(DevoraRoutes.WELCOME) {
                                WelcomeScreen(
                                    onGetStarted = {
                                        viewModel.completeWelcome()
                                        navController.navigate(DevoraRoutes.HOME) {
                                            popUpTo(DevoraRoutes.WELCOME) { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable(DevoraRoutes.HOME) {
                                DevoraBackground {
                                    HomeScreen(
                                        settings = settings,
                                        connectionStatus = connectionStatus,
                                        recentSessions = sessions,
                                        trendingPrompts = viewModel.trendingPrompts,
                                        onStartNewChat = { mode, prompt ->
                                            viewModel.startNewChat(mode, prompt)
                                            navController.navigate(DevoraRoutes.CHAT)
                                        },
                                        onOpenVoiceChat = {
                                            viewModel.startNewChat("VOICE", null)
                                            navController.navigate(DevoraRoutes.CHAT)
                                        },
                                        onOpenImageAi = {
                                            navController.navigate(DevoraRoutes.IMAGE_AI)
                                        },
                                        onOpenSession = { session ->
                                            viewModel.openSession(session)
                                            navController.navigate(DevoraRoutes.CHAT)
                                        },
                                        onOpenHistory = { navigateToTab(DevoraRoutes.HISTORY) },
                                        onOpenSettings = { navigateToTab(DevoraRoutes.SETTINGS) },
                                        modifier = Modifier.statusBarsPadding()
                                    )
                                }
                            }

                            composable(DevoraRoutes.CHAT) {
                                ChatScreen(
                                    activeSessionId = activeSessionId,
                                    messages = activeMessages,
                                    settings = settings,
                                    activeMode = activeMode,
                                    chatInput = chatInput,
                                    pendingImageUri = pendingImageUri,
                                    isGenerating = isGenerating,
                                    streamingText = streamingText,
                                    chatError = chatError,
                                    isListening = isListening,
                                    voicePartialText = voicePartialText,
                                    voiceError = voiceError,
                                    voiceNotice = voiceNotice,
                                    speakingMessageId = speakingMessageId,
                                    playbackState = playbackState,
                                    activeVoiceEngine = activeVoiceEngine,
                                    onBack = { navController.popBackStack() },
                                    onInputChange = viewModel::updateChatInput,
                                    onSend = { viewModel.sendMessage() },
                                    onQuickPrompt = viewModel::sendQuickPrompt,
                                    onStopGenerating = viewModel::stopGenerating,
                                    onNewChat = { viewModel.startNewChat("GENERAL", null) },
                                    onClearChat = viewModel::clearActiveConversation,
                                    onExportChat = {
                                        scope.launch {
                                            val exportText = viewModel.buildExportText(activeSessionId)
                                            shareConversation(context, exportText)
                                        }
                                    },
                                    onPickImage = viewModel::attachImageFromPicker,
                                    onClearPendingImage = viewModel::clearPendingImage,
                                    onToggleMic = { viewModel.toggleVoiceInput(autoSend = false) },
                                    onClearVoiceError = {
                                        viewModel.voiceManager.clearVoiceError()
                                        viewModel.clearChatError()
                                    },
                                    onRegenerateMessage = viewModel::regenerateMessage,
                                    onEditUserMessage = viewModel::editAndResendUserMessage,
                                    onSpeakMessage = viewModel::speakMessage,
                                    onPauseOrResumeVoice = viewModel::pauseOrResumeVoice,
                                    onStopVoicePlayback = viewModel::stopVoicePlayback,
                                    onSaveMemory = { text ->
                                        viewModel.saveMemory(text, "Insight")
                                    },
                                    onNotifyCopied = {
                                        scope.launch { snackbarHostState.showSnackbar("Copied to clipboard") }
                                    },
                                    onOpenSettings = { navigateToTab(DevoraRoutes.SETTINGS) }
                                )
                            }

                            composable(DevoraRoutes.HISTORY) {
                                DevoraBackground {
                                    HistoryScreen(
                                        sessions = sessions,
                                        onOpenSession = { session ->
                                            viewModel.openSession(session)
                                            navController.navigate(DevoraRoutes.CHAT)
                                        },
                                        onDeleteSession = viewModel::deleteSession,
                                        onClearAllHistory = viewModel::clearAllChatHistory,
                                        onExportSession = { session ->
                                            scope.launch {
                                                val exportText = viewModel.buildExportText(session.id)
                                                shareConversation(context, exportText)
                                            }
                                        },
                                        onStartNewChat = {
                                            viewModel.startNewChat("GENERAL", null)
                                            navController.navigate(DevoraRoutes.CHAT)
                                        },
                                        modifier = Modifier.statusBarsPadding()
                                    )
                                }
                            }

                            composable(DevoraRoutes.IMAGE_AI) {
                                ImageAiScreen(
                                    selectedImageUri = selectedStudioImageUri,
                                    studioState = imageStudioState,
                                    onSelectImage = viewModel::selectStudioImage,
                                    onAnalyzeImage = viewModel::analyzeStudioImage,
                                    onGenerateImage = viewModel::generateStudioImage,
                                    onClearState = viewModel::clearStudioState,
                                    onBack = { navController.popBackStack() },
                                    onNotifyCopied = {
                                        scope.launch { snackbarHostState.showSnackbar("Copied to clipboard") }
                                    }
                                )
                            }

                            composable(DevoraRoutes.SETTINGS) {
                                DevoraBackground {
                                    SettingsScreen(
                                        settings = settings,
                                        connectionStatus = connectionStatus,
                                        elevenLabsStatus = elevenLabsStatus,
                                        elevenLabsVoices = elevenLabsVoices,
                                        isLoadingVoices = isLoadingVoices,
                                        isPreviewingVoice = isPreviewingVoice,
                                        playbackState = playbackState,
                                        activeVoiceEngine = activeVoiceEngine,
                                        memories = memories,
                                        onSelectModel = viewModel::setSelectedModel,
                                        onSaveCustomModelId = viewModel::setCustomModelId,
                                        onSaveApiKey = viewModel::setGeminiApiKey,
                                        onSaveSystemPrompt = viewModel::setSystemPrompt,
                                        onResetSystemPrompt = viewModel::resetSystemPrompt,
                                        onSelectChatLanguage = viewModel::setChatLanguage,
                                        onSelectVoiceLanguage = viewModel::setVoiceLanguage,
                                        onToggleAutoSpeak = viewModel::setAutoSpeak,
                                        onPauseOrResumeVoice = viewModel::pauseOrResumeVoice,
                                        onStopVoice = viewModel::stopVoicePlayback,
                                        onSaveElevenLabsKey = viewModel::setElevenLabsApiKey,
                                        onTestElevenLabsConnection = { draft -> viewModel.testElevenLabsConnection(draft) },
                                        onLoadElevenLabsVoices = { draft -> viewModel.fetchElevenLabsVoices(draft) },
                                        onSelectElevenLabsVoice = viewModel::selectElevenLabsVoice,
                                        onSelectElevenLabsModel = viewModel::setElevenLabsModel,
                                        onPreviewElevenLabsVoice = { draft -> viewModel.previewElevenLabsVoice(draft) },
                                        onTestConnection = { draftKey -> viewModel.testAiConnection(draftKey) },
                                        onToggleMemory = viewModel::setMemoryEnabled,
                                        onAddMemory = { text -> viewModel.saveMemory(text, "Preference") },
                                        onUpdateMemory = viewModel::updateMemory,
                                        onDeleteMemory = viewModel::deleteMemory,
                                        onClearAllMemories = viewModel::clearAllMemories,
                                        onOpenPrivacy = { navController.navigate(DevoraRoutes.PRIVACY) },
                                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                                        modifier = Modifier.statusBarsPadding()
                                    )
                                }
                            }

                            composable(DevoraRoutes.PRIVACY) {
                                DevoraBackground {
                                    PrivacyScreen(
                                        sessionCount = sessions.size,
                                        memoryCount = memories.size,
                                        hasApiKey = settings.hasApiKey,
                                        hasElevenLabsKey = settings.hasElevenLabsKey,
                                        onClearChatHistory = viewModel::clearAllChatHistory,
                                        onClearAllMemories = viewModel::clearAllMemories,
                                        onDeleteApiKey = { viewModel.setGeminiApiKey("") },
                                        onDeleteElevenLabsKey = { viewModel.setElevenLabsApiKey("") },
                                        onBack = { navController.popBackStack() },
                                        modifier = Modifier.statusBarsPadding()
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

private fun shareConversation(context: Context, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Devora AI Conversation")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Export Devora AI Chat"))
}
