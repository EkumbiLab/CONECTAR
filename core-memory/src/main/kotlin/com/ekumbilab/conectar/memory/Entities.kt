package com.ekumbilab.conectar.memory

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Um contacto numa app de chat. O id junta a app e a conversa: "com.whatsapp|Maria". */
@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey val id: String,
    val app: String,
    val displayName: String,
    /** Língua do contacto (ISO 639). Nula até ser detetada. */
    val language: String?,
    /** true = escolhida pelo utilizador; a deteção automática já não a muda. */
    val languageManual: Boolean = false,
    val tone: String = "NEUTRO",
    val glossaryJson: String = "{}",
    val updatedAt: Long,
)

/** Últimas mensagens de cada conversa, só para dar contexto à tradução. Nunca saem do telemóvel. */
@Entity(
    tableName = "messages",
    foreignKeys = [ForeignKey(
        entity = ContactEntity::class,
        parentColumns = ["id"],
        childColumns = ["contactId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("contactId")],
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactId: String,
    val fromMe: Boolean,
    val text: String,
    val time: Long,
)
