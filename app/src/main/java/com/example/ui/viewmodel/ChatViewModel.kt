package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.FirebaseConfigMissingException
import com.example.data.ai.MitraAiRepository
import com.example.data.local.ChatRepository
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.MitraDatabase
import com.example.data.model.GenerationState
import com.example.data.model.LanguageMode
import com.example.data.model.MessageRole
import com.example.data.model.MitraPersona
import com.example.util.ImageUtils
import com.example.util.VoiceController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val chatRepository = ChatRepository(
        MitraDatabase.getInstance(application).chatDao()
    )
    private val aiRepository = MitraAiRepository(application)

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    val conversations: StateFlow<List<ConversationEntity>> = chatRepository.conversations
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val messages: StateFlow<List<MessageEntity>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else chatRepository.observeMessages(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _languageMode = MutableStateFlow(LanguageMode.AUTO)
    val languageMode: StateFlow<LanguageMode> = _languageMode.asStateFlow()

    private val _persona = MutableStateFlow(MitraPersona.DOST)
    val persona: StateFlow<MitraPersona> = _persona.asStateFlow()

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _pendingImagePath = MutableStateFlow<String?>(null)
    val pendingImagePath: StateFlow<String?> = _pendingImagePath.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val generationState: StateFlow<GenerationState> = _generationState.asStateFlow()

    private val _autoSpeakReplies = MutableStateFlow(false)
    val autoSpeakReplies: StateFlow<Boolean> = _autoSpeakReplies.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isFirebaseConfigured = MutableStateFlow(aiRepository.isFirebaseReady())
    val isFirebaseConfigured: StateFlow<Boolean> = _isFirebaseConfigured.asStateFlow()

    private var generationJob: Job? = null

    private val voiceController = VoiceController(
        context = application,
        onPartialTranscript = { partial -> _composerText.value = partial },
        onFinalTranscript = { finalText ->
            _composerText.value = finalText
        },
        onSpeechError = { errMsg ->
            _statusBanner.value = errMsg
        }
    )

    val isListening: StateFlow<Boolean> = voiceController.isListening
    val speakingMessageId: StateFlow<Long?> = voiceController.speakingMessageId

    fun refreshFirebaseStatus() {
        _isFirebaseConfigured.value = aiRepository.isFirebaseReady()
    }

    fun updateComposerText(text: String) {
        _composerText.value = text
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun setStatusBanner(message: String) {
        _statusBanner.value = message
    }

    fun setLanguageMode(mode: LanguageMode) {
        _languageMode.value = mode
        val convoId = _activeConversationId.value
        if (convoId != null) {
            viewModelScope.launch {
                chatRepository.updateLanguageMode(convoId, mode)
            }
        }
    }

    fun setPersona(newPersona: MitraPersona) {
        _persona.value = newPersona
        val convoId = _activeConversationId.value
        if (convoId != null) {
            viewModelScope.launch {
                chatRepository.updatePersona(convoId, newPersona)
            }
        }
    }

    fun toggleAutoSpeak(enabled: Boolean) {
        _autoSpeakReplies.value = enabled
        if (!enabled) {
            voiceController.stopSpeaking()
        }
    }

    fun startNewChat() {
        generationJob?.cancel()
        voiceController.stopListening()
        voiceController.stopSpeaking()
        _activeConversationId.value = null
        _generationState.value = GenerationState.Idle
        _composerText.value = ""
        _pendingImagePath.value = null
        _statusBanner.value = null
    }

    fun selectConversation(conversationId: Long) {
        generationJob?.cancel()
        voiceController.stopListening()
        voiceController.stopSpeaking()
        _generationState.value = GenerationState.Idle
        _pendingImagePath.value = null
        _activeConversationId.value = conversationId
        viewModelScope.launch {
            chatRepository.getConversationById(conversationId)?.let { convo ->
                _persona.value = MitraPersona.fromName(convo.persona)
                _languageMode.value = LanguageMode.fromName(convo.languageMode)
            }
        }
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            chatRepository.deleteConversation(conversationId)
            if (_activeConversationId.value == conversationId) {
                startNewChat()
            }
        }
    }

    fun attachImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val savedPath = ImageUtils.persistAndResizeImage(getApplication(), uri)
            if (savedPath != null) {
                _pendingImagePath.value = savedPath
            } else {
                _statusBanner.value = "Selected image could not be processed. Try another photo."
            }
        }
    }

    fun removePendingImage() {
        _pendingImagePath.value = null
    }

    fun toggleVoiceInput() {
        if (isListening.value) {
            voiceController.stopListening()
        } else {
            voiceController.startListening(_languageMode.value.speechLocale)
        }
    }

    fun toggleSpeakMessage(message: MessageEntity) {
        val preferHindi = _languageMode.value != LanguageMode.ENGLISH
        voiceController.toggleSpeak(message.id, message.text, preferHindi)
    }

    fun stopSpeaking() {
        voiceController.stopSpeaking()
    }

    fun sendCurrentMessage() {
        val text = _composerText.value.trim()
        val imagePath = _pendingImagePath.value
        if (text.isEmpty() && imagePath == null) return

        voiceController.stopListening()
        _composerText.value = ""
        _pendingImagePath.value = null
        sendMessageInternal(
            promptText = text,
            imagePath = imagePath,
            appendUserBubble = true,
            overridePersona = null
        )
    }

    fun sendStarterPrompt(prompt: String, recommendedPersona: MitraPersona) {
        _persona.value = recommendedPersona
        voiceController.stopListening()
        sendMessageInternal(
            promptText = prompt,
            imagePath = null,
            appendUserBubble = true,
            overridePersona = recommendedPersona
        )
    }

    fun retryLastError() {
        val err = _generationState.value as? GenerationState.Error ?: return
        sendMessageInternal(
            promptText = err.failedPrompt,
            imagePath = err.failedImagePath,
            appendUserBubble = false,
            overridePersona = null
        )
    }

    fun dismissError() {
        _generationState.value = GenerationState.Idle
    }

    fun regenerateLastReply() {
        val convoId = _activeConversationId.value ?: return
        viewModelScope.launch {
            val currentMessages = chatRepository.getMessagesOnce(convoId)
            val lastUserMsg = currentMessages.lastOrNull {
                MessageRole.fromName(it.role) == MessageRole.USER
            } ?: return@launch

            val lastMsg = currentMessages.lastOrNull()
            if (lastMsg != null && MessageRole.fromName(lastMsg.role) == MessageRole.MODEL) {
                chatRepository.deleteMessage(lastMsg.id)
            }

            sendMessageInternal(
                promptText = lastUserMsg.text,
                imagePath = lastUserMsg.imagePath,
                appendUserBubble = false,
                overridePersona = null
            )
        }
    }

    private fun sendMessageInternal(
        promptText: String,
        imagePath: String?,
        appendUserBubble: Boolean,
        overridePersona: MitraPersona?
    ) {
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            val activePersona = overridePersona ?: _persona.value
            val activeLang = _languageMode.value
            var convoId = _activeConversationId.value

            if (convoId == null) {
                convoId = chatRepository.createConversation(
                    titleSeed = promptText,
                    persona = activePersona,
                    languageMode = activeLang
                )
                _activeConversationId.value = convoId
            }

            val historyBeforeSend = chatRepository.getMessagesOnce(convoId)

            if (appendUserBubble) {
                chatRepository.addMessage(
                    conversationId = convoId,
                    role = MessageRole.USER,
                    text = promptText,
                    imagePath = imagePath
                )
            }

            _generationState.value = GenerationState.Loading
            _statusBanner.value = null

            try {
                val bitmap = ImageUtils.loadBitmapFromPath(imagePath)
                val fullReply = aiRepository.streamReply(
                    historyMessages = if (appendUserBubble) {
                        historyBeforeSend
                    } else {
                        historyBeforeSend.dropLastWhile {
                            MessageRole.fromName(it.role) == MessageRole.USER && it.text == promptText
                        }
                    },
                    userPrompt = promptText,
                    imageBitmap = bitmap,
                    persona = activePersona,
                    languageMode = activeLang,
                    onStreamingUpdate = { partial ->
                        _generationState.value = GenerationState.Streaming(partial)
                    }
                )

                if (fullReply.isNotBlank()) {
                    val savedId = chatRepository.addMessage(
                        conversationId = convoId,
                        role = MessageRole.MODEL,
                        text = fullReply.trim()
                    )
                    _generationState.value = GenerationState.Idle
                    if (_autoSpeakReplies.value) {
                        voiceController.speak(
                            messageId = savedId,
                            rawText = fullReply,
                            preferHindi = activeLang != LanguageMode.ENGLISH
                        )
                    }
                } else {
                    _generationState.value = GenerationState.Error(
                        message = "Mitra could not generate a reply for this prompt. Please try again.",
                        failedPrompt = promptText,
                        failedImagePath = imagePath
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini streaming timed out", e)
                _generationState.value = GenerationState.Error(
                    message = "Response timed out. Please check your internet and try again.",
                    failedPrompt = promptText,
                    failedImagePath = imagePath
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseConfigMissingException) {
                Log.e(TAG, "Firebase missing in APK", e)
                _isFirebaseConfigured.value = false
                _generationState.value = GenerationState.Error(
                    message = e.message ?: "Firebase is not initialized in this APK.",
                    failedPrompt = promptText,
                    failedImagePath = imagePath,
                    isFirebaseConfigError = true
                )
            } catch (e: Exception) {
                Log.e(TAG, "Gemini chat request failed", e)
                val rawMessage = e.localizedMessage.orEmpty()
                val userFriendly = when {
                    rawMessage.contains("403") || rawMessage.contains("App Check", ignoreCase = true) ->
                        "App Check rejected this request (HTTP 403). In AI Studio Preview this works automatically; for standalone GitHub debug APKs, register the debug token from Logcat in Firebase Console or install a release build."
                    rawMessage.contains("Default FirebaseApp", ignoreCase = true) ->
                        "Firebase is not initialized in this APK. Make sure app/google-services.json is included in your repository and rebuild."
                    else -> rawMessage.ifBlank { "Something went wrong while contacting Mitra AI." }
                }
                _generationState.value = GenerationState.Error(
                    message = userFriendly,
                    failedPrompt = promptText,
                    failedImagePath = imagePath,
                    isFirebaseConfigError = rawMessage.contains("FirebaseApp", ignoreCase = true) ||
                        rawMessage.contains("403") ||
                        rawMessage.contains("App Check", ignoreCase = true)
                )
            }
        }
    }

    override fun onCleared() {
        voiceController.release()
        super.onCleared()
    }
}
