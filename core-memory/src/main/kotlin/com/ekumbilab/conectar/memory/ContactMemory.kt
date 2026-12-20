package com.ekumbilab.conectar.memory

import android.content.Context
import com.ekumbilab.conectar.translate.ContextMessage
import com.ekumbilab.conectar.translate.Languages
import com.ekumbilab.conectar.translate.Tone
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Implementado pela Application; os módulos pedem a memória aqui. */
interface MemoryProvider {
    val memory: ContactMemory
}

/** Regras puras da memória (testáveis sem Android). */
object ContactLogic {
    const val CONTEXT_SIZE = 20

    /** Apps de chat lidas pelo Conectar (regra do projecto). */
    val WHITELIST = setOf("com.whatsapp", "com.whatsapp.w4b", "com.facebook.orca", "org.telegram.messenger")

    fun contactId(app: String, conversation: String): String = "$app|${conversation.trim()}"

    /**
     * Língua a guardar depois de uma mensagem recebida: a escolha manual nunca muda;
     * a automática só muda quando a deteção é fiável (código conhecido e mensagem com 3+ palavras).
     */
    fun updatedLanguage(current: String?, manual: Boolean, detected: String?, text: String): String? {
        if (manual) return current
        val d = detected?.let(Languages::normalize)?.takeIf { it.isNotBlank() && it != "und" } ?: return current
        if (current == null) return d
        val words = text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        return if (words >= 3) d else current
    }

    private val glossarySerializer = MapSerializer(String.serializer(), String.serializer())

    fun encodeGlossary(map: Map<String, String>): String = Json.encodeToString(glossarySerializer, map)

    fun decodeGlossary(json: String): Map<String, String> =
        runCatching { Json.decodeFromString(glossarySerializer, json) }.getOrDefault(emptyMap())

    fun toneOf(raw: String): Tone = runCatching { Tone.valueOf(raw) }.getOrDefault(Tone.NEUTRO)
}

/** Memória por contacto: língua, tom, glossário e as últimas 20 mensagens. Tudo cifrado no telemóvel. */
class ContactMemory(private val dao: MemoryDao, private val clock: () -> Long = System::currentTimeMillis) {

    fun contacts(): Flow<List<ContactEntity>> = dao.contacts()

    suspend fun contact(id: String): ContactEntity? = dao.contact(id)

    /** Regista uma mensagem recebida e atualiza a língua do contacto. */
    suspend fun rememberIncoming(app: String, conversation: String, text: String, detectedLang: String?): ContactEntity {
        val id = ContactLogic.contactId(app, conversation)
        val now = clock()
        val old = dao.contact(id)
        val updated = ContactEntity(
            id = id,
            app = app,
            displayName = conversation,
            language = ContactLogic.updatedLanguage(old?.language, old?.languageManual == true, detectedLang, text),
            languageManual = old?.languageManual == true,
            tone = old?.tone ?: Tone.NEUTRO.name,
            glossaryJson = old?.glossaryJson ?: "{}",
            updatedAt = now,
        )
        dao.upsert(updated)
        dao.insert(MessageEntity(contactId = id, fromMe = false, text = text, time = now))
        dao.trim(id, ContactLogic.CONTEXT_SIZE)
        return updated
    }

    /** Regista a resposta enviada pelo utilizador (já traduzida). */
    suspend fun rememberOutgoing(contactId: String, text: String) {
        if (dao.contact(contactId) == null) return
        dao.insert(MessageEntity(contactId = contactId, fromMe = true, text = text, time = clock()))
        dao.trim(contactId, ContactLogic.CONTEXT_SIZE)
    }

    suspend fun context(contactId: String): List<ContextMessage> =
        dao.recent(contactId, ContactLogic.CONTEXT_SIZE).map { ContextMessage(it.fromMe, it.text) }

    suspend fun setLanguage(contactId: String, language: String?) {
        val c = dao.contact(contactId) ?: return
        dao.upsert(c.copy(language = language?.let(Languages::normalize), languageManual = language != null, updatedAt = clock()))
    }

    suspend fun setTone(contactId: String, tone: Tone) {
        val c = dao.contact(contactId) ?: return
        dao.upsert(c.copy(tone = tone.name, updatedAt = clock()))
    }

    suspend fun setGlossary(contactId: String, glossary: Map<String, String>) {
        val c = dao.contact(contactId) ?: return
        dao.upsert(c.copy(glossaryJson = ContactLogic.encodeGlossary(glossary), updatedAt = clock()))
    }

    suspend fun forget(contactId: String) = dao.deleteContact(contactId)

    suspend fun forgetAll() = dao.deleteAll()

    companion object {
        /** Abre a memória cifrada do telemóvel. */
        fun open(context: Context): ContactMemory = ContactMemory(ConectarDatabase.get(context).dao())
    }
}
