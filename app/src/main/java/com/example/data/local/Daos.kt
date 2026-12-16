package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM cached_conversations ORDER BY isPinned DESC, lastMessageAtMillis DESC, updatedAtMillis DESC LIMIT 250")
    fun observeConversations(): Flow<List<CachedConversationEntity>>

    @Query("SELECT * FROM cached_conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: String): CachedConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(conversations: List<CachedConversationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(conversation: CachedConversationEntity)

    @Query(
        "DELETE FROM cached_conversations WHERE id NOT IN " +
            "(SELECT id FROM cached_conversations ORDER BY isPinned DESC, lastMessageAtMillis DESC, updatedAtMillis DESC LIMIT :keepLimit)"
    )
    suspend fun pruneOlderThanTop(keepLimit: Int = 250)

    @Transaction
    suspend fun replaceTopConversations(conversations: List<CachedConversationEntity>, keepLimit: Int = 250) {
        val bounded = conversations.take(keepLimit)
        bounded.chunked(100).forEach { chunk ->
            insertAll(chunk)
        }
        pruneOlderThanTop(keepLimit)
    }

    @Query("DELETE FROM cached_conversations WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM cached_conversations")
    suspend fun clearAll()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM cached_messages WHERE conversationId = :conversationId ORDER BY createdAtMillis ASC LIMIT 200")
    fun observeAllMessages(conversationId: String): Flow<List<CachedMessageEntity>>

    @Query("SELECT * FROM cached_messages WHERE conversationId = :conversationId ORDER BY createdAtMillis DESC LIMIT :limit")
    fun observePagedMessages(conversationId: String, limit: Int): Flow<List<CachedMessageEntity>>

    @Query("SELECT COUNT(*) FROM cached_messages WHERE conversationId = :conversationId")
    suspend fun getMessageCount(conversationId: String): Int

    @Query("SELECT * FROM cached_messages WHERE syncStatus = :status ORDER BY createdAtMillis ASC")
    suspend fun getPendingMessages(status: String = CachedMessageEntity.SYNC_SENDING): List<CachedMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(messages: List<CachedMessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: CachedMessageEntity)

    @Query(
        "DELETE FROM cached_messages WHERE conversationId = :conversationId AND id NOT IN " +
            "(SELECT id FROM cached_messages WHERE conversationId = :conversationId ORDER BY createdAtMillis DESC LIMIT :keepLimit)"
    )
    suspend fun pruneMessagesForConversation(conversationId: String, keepLimit: Int = 200)

    @Transaction
    suspend fun upsertAndPrune(conversationId: String, messages: List<CachedMessageEntity>, keepLimit: Int = 200) {
        messages.chunked(50).forEach { chunk ->
            insertAll(chunk)
        }
        pruneMessagesForConversation(conversationId, keepLimit)
    }

    @Query("UPDATE cached_messages SET syncStatus = :newStatus WHERE id = :messageId")
    suspend fun updateSyncStatus(messageId: String, newStatus: String)

    @Query("DELETE FROM cached_messages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM cached_messages WHERE conversationId = :conversationId")
    suspend fun deleteByConversation(conversationId: String)

    @Query("DELETE FROM cached_messages")
    suspend fun clearAll()
}

@Dao
interface LinkPreviewDao {
    @Query("SELECT * FROM cached_link_previews WHERE normalizedUrl = :normalizedUrl LIMIT 1")
    suspend fun getByUrl(normalizedUrl: String): CachedLinkPreviewEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedLinkPreviewEntity)

    @Query("DELETE FROM cached_link_previews WHERE cachedAtMillis < :minValidMillis")
    suspend fun pruneExpired(minValidMillis: Long)
}
