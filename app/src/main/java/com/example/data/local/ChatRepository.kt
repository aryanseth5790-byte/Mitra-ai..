package com.example.data.local

import com.example.data.model.LanguageMode
import com.example.data.model.MessageRole
import com.example.data.model.MitraPersona
import kotlinx.coroutines.flow.Flow

class ChatRepository(private val chatDao: ChatDao) {
    val conversations: Flow<List<ConversationEntity>> = chatDao.observeConversations()

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        chatDao.observeMessages(conversationId)

    suspend fun getMessagesOnce(conversationId: Long): List<MessageEntity> =
        chatDao.getMessagesOnce(conversationId)

    suspend fun getConversationById(conversationId: Long): ConversationEntity? =
        chatDao.getConversationById(conversationId)

    suspend fun createConversation(
        titleSeed: String,
        persona: MitraPersona,
        languageMode: LanguageMode
    ): Long {
        val now = System.currentTimeMillis()
        val trimmed = titleSeed.trim().replace(Regex("\\s+"), " ")
        val title = when {
            trimmed.isEmpty() -> "Photo Question"
            trimmed.length > 42 -> trimmed.take(42).trimEnd() + "…"
            else -> trimmed
        }
        return chatDao.insertConversation(
            ConversationEntity(
                title = title,
                persona = persona.name,
                languageMode = languageMode.name,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun addMessage(
        conversationId: Long,
        role: MessageRole,
        text: String,
        imagePath: String? = null
    ): Long {
        val now = System.currentTimeMillis()
        val id = chatDao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = role.name,
                text = text,
                imagePath = imagePath,
                timestamp = now
            )
        )
        chatDao.touchConversation(conversationId, now)
        return id
    }

    suspend fun updatePersona(conversationId: Long, persona: MitraPersona) {
        chatDao.updatePersona(conversationId, persona.name, System.currentTimeMillis())
    }

    suspend fun updateLanguageMode(conversationId: Long, languageMode: LanguageMode) {
        chatDao.updateLanguageMode(conversationId, languageMode.name, System.currentTimeMillis())
    }

    suspend fun deleteConversation(conversationId: Long) {
        chatDao.deleteConversation(conversationId)
    }

    suspend fun deleteMessage(messageId: Long) {
        chatDao.deleteMessageById(messageId)
    }
}
