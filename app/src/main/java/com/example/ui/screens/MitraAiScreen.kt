package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.GenerationState
import com.example.data.model.MessageRole
import com.example.ui.components.AiMessageRow
import com.example.ui.components.AttachmentPickerSheet
import com.example.ui.components.ComposerBar
import com.example.ui.components.ErrorRecoveryCard
import com.example.ui.components.HistoryDrawerContent
import com.example.ui.components.LanguageChipRow
import com.example.ui.components.MitraEmblem
import com.example.ui.components.PersonaSettingsSheet
import com.example.ui.components.ThinkingIndicatorRow
import com.example.ui.components.UserMessageBubble
import com.example.ui.components.WelcomeStateView
import com.example.ui.viewmodel.ChatViewModel
import com.example.util.ImageUtils
import kotlinx.coroutines.launch

@Composable
fun MitraAiScreen(viewModel: ChatViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val languageMode by viewModel.languageMode.collectAsStateWithLifecycle()
    val persona by viewModel.persona.collectAsStateWithLifecycle()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val pendingImagePath by viewModel.pendingImagePath.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val autoSpeakReplies by viewModel.autoSpeakReplies.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val speakingMessageId by viewModel.speakingMessageId.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isFirebaseReady by viewModel.isFirebaseConfigured.collectAsStateWithLifecycle()

    var showAttachSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val micPermissionDeniedMsg = stringResource(R.string.permission_mic_denied)
    val cameraPermissionDeniedMsg = stringResource(R.string.permission_camera_denied)

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImageFromUri(uri)
        }
    }

    // Camera capture via FileProvider URI
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            pendingCameraUri?.let { viewModel.attachImageFromUri(it) }
        }
        pendingCameraUri = null
    }

    fun launchCameraCapture() {
        val file = ImageUtils.createCameraCaptureFile(context)
        val uri = ImageUtils.getUriForFile(context, file)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            viewModel.setStatusBanner(cameraPermissionDeniedMsg)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleVoiceInput()
        } else {
            viewModel.setStatusBanner(micPermissionDeniedMsg)
        }
    }

    fun requestVoiceOrToggle() {
        if (isListening) {
            viewModel.toggleVoiceInput()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.toggleVoiceInput()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun requestCameraAndCapture() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(messages.size, generationState) {
        val extraItem = if (generationState !is GenerationState.Idle) 1 else 0
        val total = messages.size + extraItem
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            HistoryDrawerContent(
                conversations = conversations,
                activeConversationId = activeConversationId,
                onNewChat = {
                    viewModel.startNewChat()
                    scope.launch { drawerState.close() }
                },
                onSelectConversation = { id ->
                    viewModel.selectConversation(id)
                    scope.launch { drawerState.close() }
                },
                onDeleteConversation = { id ->
                    viewModel.deleteConversation(id)
                },
                onCloseDrawer = {
                    scope.launch { drawerState.close() }
                }
            )
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .statusBarsPadding()
                        .imePadding()
                ) {
                    // Top App Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("open_drawer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = stringResource(R.string.cd_open_drawer),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showSettingsSheet = true }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("header_persona_button")
                        ) {
                            MitraEmblem(sizeDp = 36)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${persona.displayName} · ${languageMode.chipLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = { viewModel.startNewChat() },
                            modifier = Modifier.testTag("new_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RateReview,
                                contentDescription = stringResource(R.string.cd_new_chat),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("open_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.cd_open_settings),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Language quick-switch chip row
                    LanguageChipRow(
                        selectedMode = languageMode,
                        onSelectMode = { viewModel.setLanguageMode(it) }
                    )

                    // Optional Firebase missing warning banner if APK ever lacks google-services.json
                    AnimatedVisibility(visible = !isFirebaseReady) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.error_firebase_missing),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    // Main conversation area
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (messages.isEmpty() && generationState is GenerationState.Idle) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.Center
                            ) {
                                WelcomeStateView(
                                    persona = persona,
                                    onStarterSelected = { starter ->
                                        viewModel.sendStarterPrompt(
                                            prompt = starter.prompt,
                                            recommendedPersona = starter.recommendedPersona
                                        )
                                    }
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                val lastModelIndex = messages.indexOfLast {
                                    MessageRole.fromName(it.role) == MessageRole.MODEL
                                }
                                itemsIndexed(
                                    items = messages,
                                    key = { _, msg -> msg.id }
                                ) { index, message ->
                                    if (MessageRole.fromName(message.role) == MessageRole.USER) {
                                        UserMessageBubble(message = message)
                                    } else {
                                        AiMessageRow(
                                            text = message.text,
                                            isSpeaking = speakingMessageId == message.id,
                                            showActions = true,
                                            isLastAiMessage = index == lastModelIndex &&
                                                generationState is GenerationState.Idle,
                                            onToggleSpeak = { viewModel.toggleSpeakMessage(message) },
                                            onRegenerate = { viewModel.regenerateLastReply() }
                                        )
                                    }
                                }

                                when (val state = generationState) {
                                    is GenerationState.Idle -> Unit
                                    is GenerationState.Loading -> item(key = "gen_loading") {
                                        ThinkingIndicatorRow()
                                    }
                                    is GenerationState.Streaming -> item(key = "gen_streaming") {
                                        AiMessageRow(
                                            text = state.partialText,
                                            isSpeaking = false,
                                            showActions = false,
                                            isLastAiMessage = false,
                                            onToggleSpeak = {},
                                            onRegenerate = {}
                                        )
                                    }
                                    is GenerationState.Error -> item(key = "gen_error") {
                                        ErrorRecoveryCard(
                                            message = state.message,
                                            onRetry = { viewModel.retryLastError() },
                                            onDismiss = { viewModel.dismissError() }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Composer Bar
                    ComposerBar(
                        text = composerText,
                        pendingImagePath = pendingImagePath,
                        isListening = isListening,
                        isBusy = generationState is GenerationState.Loading ||
                            generationState is GenerationState.Streaming,
                        onTextChange = { viewModel.updateComposerText(it) },
                        onAttachClick = { showAttachSheet = true },
                        onRemoveImage = { viewModel.removePendingImage() },
                        onSendClick = { viewModel.sendCurrentMessage() },
                        onVoiceClick = { requestVoiceOrToggle() },
                        modifier = Modifier.navigationBarsPadding()
                    )
                }
            }
        }
    }

    if (showAttachSheet) {
        AttachmentPickerSheet(
            onPickCamera = { requestCameraAndCapture() },
            onPickGallery = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { showAttachSheet = false }
        )
    }

    if (showSettingsSheet) {
        PersonaSettingsSheet(
            selectedPersona = persona,
            autoSpeak = autoSpeakReplies,
            isFirebaseReady = isFirebaseReady,
            onSelectPersona = { viewModel.setPersona(it) },
            onToggleAutoSpeak = { viewModel.toggleAutoSpeak(it) },
            onDismiss = { showSettingsSheet = false }
        )
    }
}
