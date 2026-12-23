package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.School
import androidx.compose.ui.graphics.vector.ImageVector

enum class LanguageMode(
    val chipLabel: String,
    val shortBadge: String,
    val speechLocale: String,
    val systemDirective: String
) {
    AUTO(
        chipLabel = "Auto",
        shortBadge = "HI",
        speechLocale = "hi-IN",
        systemDirective = "Detect the user's language automatically. If they write in Devanagari Hindi, reply in natural Devanagari Hindi. If they write in Hinglish (Hindi in Roman script), reply in smooth, natural Hinglish. If they write in English, reply in clear, warm English."
    ),
    HINDI(
        chipLabel = "हिन्दी",
        shortBadge = "हि",
        speechLocale = "hi-IN",
        systemDirective = "Always respond in clear, natural, everyday Hindi written in Devanagari script (हिन्दी). Use simple Hindi words that sound friendly and easy to read."
    ),
    HINGLISH(
        chipLabel = "Hinglish",
        shortBadge = "HG",
        speechLocale = "hi-IN",
        systemDirective = "Always respond in natural Hinglish (conversational Hindi written in Roman/English letters mixed with everyday English words, like friends chat on WhatsApp in India)."
    ),
    ENGLISH(
        chipLabel = "English",
        shortBadge = "EN",
        speechLocale = "en-IN",
        systemDirective = "Always respond in clear, concise, friendly English. Use Indian English conventions where naturally helpful."
    );

    companion object {
        fun fromName(name: String): LanguageMode =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class MitraPersona(
    val displayName: String,
    val tagline: String,
    val icon: ImageVector,
    val systemPrompt: String
) {
    DOST(
        displayName = "Dost",
        tagline = "Friendly & warm everyday buddy",
        icon = Icons.Rounded.EmojiEmotions,
        systemPrompt = "You are Mitra AI in 'Dost' mode — a warm, supportive, witty Indian best friend who listens well, gives practical everyday advice, cracks tasteful jokes when asked, and keeps replies crisp and helpful."
    ),
    TEACHER(
        displayName = "Teacher",
        tagline = "Step-by-step simple explanations",
        icon = Icons.Rounded.School,
        systemPrompt = "You are Mitra AI in 'Teacher' mode — a patient, encouraging Indian tutor. Break complex topics into simple steps with relatable real-life examples, bullet points, and a quick recap at the end."
    ),
    CODER(
        displayName = "Coder",
        tagline = "Clean code & bug-fixing help",
        icon = Icons.Rounded.Code,
        systemPrompt = "You are Mitra AI in 'Coder' mode — a sharp senior software engineer. Give clean, accurate code inside triple-backtick code blocks, explain key lines clearly, and point out common pitfalls or edge cases."
    ),
    WRITER(
        displayName = "Writer",
        tagline = "Wishes, captions, emails & shayari",
        icon = Icons.Rounded.EditNote,
        systemPrompt = "You are Mitra AI in 'Writer' mode — a creative wordsmith skilled in heartfelt wishes, emails, social captions, stories, and tasteful Hindi/Urdu shayari. Match the requested tone effortlessly."
    );

    companion object {
        fun fromName(name: String): MitraPersona =
            entries.firstOrNull { it.name == name } ?: DOST
    }
}

enum class MessageRole {
    USER,
    MODEL;

    companion object {
        fun fromName(name: String): MessageRole =
            entries.firstOrNull { it.name == name } ?: USER
    }
}

data class StarterPrompt(
    val title: String,
    val subtitle: String,
    val prompt: String,
    val icon: ImageVector,
    val recommendedPersona: MitraPersona
)

val DefaultStarterPrompts = listOf(
    StarterPrompt(
        title = "Birthday Wish",
        subtitle = "Hindi aur English mix me",
        prompt = "Mere best friend ke liye ek pyaari si birthday wish likho Hindi aur English mix me.",
        icon = Icons.Rounded.AutoAwesome,
        recommendedPersona = MitraPersona.WRITER
    ),
    StarterPrompt(
        title = "Explain Simply",
        subtitle = "Black hole kaise banta hai?",
        prompt = "Black hole kaise banta hai? Bilkul simple Hinglish me samjhao jaise ek friend samjhata hai.",
        icon = Icons.Rounded.School,
        recommendedPersona = MitraPersona.TEACHER
    ),
    StarterPrompt(
        title = "Funny Hindi Joke",
        subtitle = "Mood fresh karne ke liye",
        prompt = "Ek bilkul mast aur funny Hindi joke sunao!",
        icon = Icons.Rounded.EmojiEmotions,
        recommendedPersona = MitraPersona.DOST
    ),
    StarterPrompt(
        title = "Kotlin Code Help",
        subtitle = "Clean palindrome function",
        prompt = "Kotlin me palindrome check karne ka clean function likho aur Hinglish me explain karo.",
        icon = Icons.Rounded.Code,
        recommendedPersona = MitraPersona.CODER
    )
)

sealed interface GenerationState {
    data object Idle : GenerationState
    data object Loading : GenerationState
    data class Streaming(val partialText: String) : GenerationState
    data class Error(
        val message: String,
        val failedPrompt: String,
        val failedImagePath: String? = null,
        val isFirebaseConfigError: Boolean = false
    ) : GenerationState
}
