package com.ekumbilab.conectar.memory

import com.ekumbilab.conectar.translate.Tone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** DAO em memória para testar as regras sem Android. */
private class FakeDao : MemoryDao {
    val contacts = linkedMapOf<String, ContactEntity>()
    val messages = mutableListOf<MessageEntity>()
    private var nextId = 1L

    override suspend fun contact(id: String) = contacts[id]
    override fun contacts(): Flow<List<ContactEntity>> = MutableStateFlow(contacts.values.toList())
    override suspend fun upsert(contact: ContactEntity) { contacts[contact.id] = contact }
    override suspend fun deleteContact(id: String) { contacts.remove(id); messages.removeAll { it.contactId == id } }
    override suspend fun insert(message: MessageEntity) { messages += message.copy(id = nextId++) }
    override suspend fun recent(contactId: String, limit: Int) =
        messages.filter { it.contactId == contactId }.sortedWith(compareBy({ it.time }, { it.id })).takeLast(limit)
    override suspend fun trim(contactId: String, keep: Int) {
        val keepIds = recent(contactId, keep).map { it.id }.toSet()
        messages.removeAll { it.contactId == contactId && it.id !in keepIds }
    }
    override suspend fun deleteAll() { contacts.clear(); messages.clear() }
}

class ContactMemoryTest {

    private var now = 1_000L
    private val dao = FakeDao()
    private val memory = ContactMemory(dao) { now++ }

    @Test
    fun primeiraMensagem_guardaLinguaDetetada() = runTest {
        val c = memory.rememberIncoming("com.whatsapp", "Marie", "Bonjour", "fr")
        assertEquals("fr", c.language)
        assertEquals("com.whatsapp|Marie", c.id)
    }

    @Test
    fun mensagemCurta_naoMudaALingua() = runTest {
        memory.rememberIncoming("com.whatsapp", "Marie", "Bonjour, comment ça va ?", "fr")
        val c = memory.rememberIncoming("com.whatsapp", "Marie", "ok", "en")
        assertEquals("fr", c.language)
    }

    @Test
    fun linguaManual_nuncaMuda() = runTest {
        val id = memory.rememberIncoming("com.whatsapp", "Li", "你好", "zh").id
        memory.setLanguage(id, "en")
        val c = memory.rememberIncoming("com.whatsapp", "Li", "我们明天见面好吗 朋友", "zh")
        assertEquals("en", c.language)
        assertTrue(c.languageManual)
    }

    @Test
    fun contexto_guardaSoAsUltimas20() = runTest {
        repeat(25) { memory.rememberIncoming("org.telegram.messenger", "Ana", "mensagem $it", "pt") }
        val ctx = memory.context("org.telegram.messenger|Ana")
        assertEquals(20, ctx.size)
        assertEquals("mensagem 5", ctx.first().text)
        assertEquals("mensagem 24", ctx.last().text)
    }

    @Test
    fun respostaEnviada_entraNoContexto() = runTest {
        val id = memory.rememberIncoming("com.whatsapp", "John", "How are you doing today?", "en").id
        memory.rememberOutgoing(id, "I'm fine, thanks!")
        val ctx = memory.context(id)
        assertFalse(ctx.first().fromMe)
        assertTrue(ctx.last().fromMe)
    }

    @Test
    fun tomEGlossario_saoGuardados() = runTest {
        val id = memory.rememberIncoming("com.whatsapp", "Fornecedor", "Price list attached for you", "en").id
        memory.setTone(id, Tone.COMERCIAL)
        memory.setGlossary(id, mapOf("cimento" to "cement"))
        val c = memory.contact(id)!!
        assertEquals(Tone.COMERCIAL, ContactLogic.toneOf(c.tone))
        assertEquals(mapOf("cimento" to "cement"), ContactLogic.decodeGlossary(c.glossaryJson))
    }

    @Test
    fun esquecer_apagaContactoEMensagens() = runTest {
        val id = memory.rememberIncoming("com.whatsapp", "X", "hello there friend", "en").id
        memory.forget(id)
        assertNull(memory.contact(id))
        assertTrue(memory.context(id).isEmpty())
    }

    @Test
    fun regras_listaBrancaEDetecaoDesconhecida() {
        assertTrue("com.whatsapp" in ContactLogic.WHITELIST)
        assertFalse("com.instagram.android" in ContactLogic.WHITELIST)
        assertEquals("pt", ContactLogic.updatedLanguage("pt", false, "und", "uma frase com palavras"))
        assertEquals("pt", ContactLogic.updatedLanguage(null, false, "pt-BR", "oi"))
        assertEquals(emptyMap<String, String>(), ContactLogic.decodeGlossary("lixo"))
    }
}
