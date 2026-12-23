package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.MessageEntity
import com.example.data.model.LanguageMode
import com.example.data.model.MessageRole
import com.example.data.model.MitraPersona
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "MitraAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_HISTORY_MESSAGES = 16

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class FirebaseConfigMissingException(message: String) : IllegalStateException(message)

class MitraAiRepository(private val context: Context) {

    fun isFirebaseReady(): Boolean = try {
        FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
    } catch (e: Exception) {
        Log.e(TAG, "Firebase initialization check failed", e)
        false
    }

    private fun buildSystemInstruction(
        persona: MitraPersona,
        languageMode: LanguageMode
    ): Content = content {
        text(
            buildString {
                appendLine(persona.systemPrompt)
                appendLine()
                appendLine("Language instructions:")
                appendLine(languageMode.systemDirective)
                appendLine()
                appendLine("Formatting guidelines:")
                appendLine("- Be concise, clear, and well-structured for a mobile phone screen.")
                appendLine("- Use short paragraphs, bullet points, or bold highlights when helpful.")
                appendLine("- Wrap code snippets in triple-backtick blocks with the language tag.")
                appendLine("- Never say you are an AI model built by any specific company platform; you are Mitra AI.")
            }
        )
    }

    private fun createModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                this.thinkingLevel = thinkingLevel
            }
        },
        systemInstruction = systemInstruction
    )

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; switching to fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Streams a bilingual/multimodal reply from Gemini via Firebase AI Logic.
     * Emits accumulated text via [onStreamingUpdate] as soon as non-empty chunks arrive.
     */
    suspend fun streamReply(
        historyMessages: List<MessageEntity>,
        userPrompt: String,
        imageBitmap: Bitmap?,
        persona: MitraPersona,
        languageMode: LanguageMode,
        onStreamingUpdate: (String) -> Unit
    ): String {
        if (!isFirebaseReady()) {
            throw FirebaseConfigMissingException(
                "Firebase is not initialized in this APK. Ensure app/google-services.json is included in your repository and rebuild."
            )
        }

        val instruction = buildSystemInstruction(persona, languageMode)
        val primary by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW, instruction) }
        val fallback by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, instruction) }

        val chatHistory = historyMessages
            .takeLast(MAX_HISTORY_MESSAGES)
            .filter { it.text.isNotBlank() }
            .map { entity ->
                val role = if (MessageRole.fromName(entity.role) == MessageRole.USER) "user" else "model"
                content(role) { text(entity.text) }
            }

        val promptText = userPrompt.trim().ifEmpty {
            when (languageMode) {
                LanguageMode.HINDI -> "इस इमेज को ध्यान से देखकर हिंदी में समझाओ।"
                LanguageMode.HINGLISH -> "Is image ko dhyaan se dekhkar simple Hinglish me samjhao."
                LanguageMode.ENGLISH -> "Describe and explain this image clearly."
                LanguageMode.AUTO -> "Is image ko dhyaan se dekhkar simple aur helpful tarike se samjhao."
            }
        }

        val userContent = content("user") {
            if (imageBitmap != null) {
                image(imageBitmap)
            }
            text(promptText)
        }

        return runWithFallback(primary = primary, fallback = fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onStreamingUpdate(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }
}
