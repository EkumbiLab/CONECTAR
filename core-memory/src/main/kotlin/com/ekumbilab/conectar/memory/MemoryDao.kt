package com.ekumbilab.conectar.memory

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {

    @Query("SELECT * FROM contacts WHERE id = :id")
    suspend fun contact(id: String): ContactEntity?

    @Query("SELECT * FROM contacts ORDER BY updatedAt DESC")
    fun contacts(): Flow<List<ContactEntity>>

    @Upsert
    suspend fun upsert(contact: ContactEntity)

    @Query("DELETE FROM contacts WHERE id = :id")
    suspend fun deleteContact(id: String)

    @Insert
    suspend fun insert(message: MessageEntity)

    /** As [limit] mensagens mais recentes, da mais antiga para a mais nova. */
    @Query(
        "SELECT * FROM (SELECT * FROM messages WHERE contactId = :contactId ORDER BY time DESC, id DESC LIMIT :limit) " +
            "ORDER BY time ASC, id ASC"
    )
    suspend fun recent(contactId: String, limit: Int): List<MessageEntity>

    /** Apaga tudo menos as [keep] mensagens mais recentes da conversa. */
    @Query(
        "DELETE FROM messages WHERE contactId = :contactId AND id NOT IN " +
            "(SELECT id FROM messages WHERE contactId = :contactId ORDER BY time DESC, id DESC LIMIT :keep)"
    )
    suspend fun trim(contactId: String, keep: Int)

    @Query("DELETE FROM contacts")
    suspend fun deleteAll()
}
