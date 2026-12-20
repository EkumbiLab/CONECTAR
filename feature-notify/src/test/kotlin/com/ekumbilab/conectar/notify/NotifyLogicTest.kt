package com.ekumbilab.conectar.notify

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotifyLogicTest {

    private val logic = NotifyLogic(ownPackage = "com.ekumbilab.conectar")

    private fun msg(app: String = "com.whatsapp", conv: String = "Marie", text: String = "Bonjour !",
                    group: Boolean = false, summary: Boolean = false) =
        IncomingMessage(app, conv, text, group, summary)

    @Test
    fun mensagemDoWhatsApp_eTraduzida() {
        assertTrue(logic.shouldTranslate(msg()))
    }

    @Test
    fun appsForaDaListaBranca_saoIgnoradas() {
        assertFalse(logic.shouldTranslate(msg(app = "com.instagram.android")))
        assertFalse(logic.shouldTranslate(msg(app = "com.google.android.gm")))
        assertFalse(logic.shouldTranslate(msg(app = "com.ekumbilab.conectar")))
    }

    @Test
    fun telegramEMessenger_saoAceites() {
        assertTrue(logic.shouldTranslate(msg(app = "org.telegram.messenger", text = "Привет")))
        assertTrue(logic.shouldTranslate(msg(app = "com.facebook.orca", text = "Hi!")))
        assertTrue(logic.shouldTranslate(msg(app = "com.whatsapp.w4b", text = "Hola")))
    }

    @Test
    fun mesmaMensagemDuasVezes_soTraduzUma() {
        assertTrue(logic.shouldTranslate(msg(text = "Salut")))
        assertFalse(logic.shouldTranslate(msg(text = "Salut")))
        assertTrue(logic.shouldTranslate(msg(text = "Salut", conv = "Paul")))
    }

    @Test
    fun gruposEResumos_ficamDeFora() {
        assertFalse(logic.shouldTranslate(msg(group = true)))
        assertFalse(logic.shouldTranslate(msg(summary = true, text = "outra")))
    }

    @Test
    fun textosDoSistema_naoSaoMensagens() {
        assertTrue(NotifyLogic.looksLikeSystemText("3 new messages"))
        assertTrue(NotifyLogic.looksLikeSystemText("5 messages from 2 chats"))
        assertTrue(NotifyLogic.looksLikeSystemText("4 mensagens novas"))
        assertTrue(NotifyLogic.looksLikeSystemText("📷 Foto"))
        assertFalse(NotifyLogic.looksLikeSystemText("Can you send me 3 messages?"))
        assertFalse(NotifyLogic.looksLikeSystemText("Bom dia"))
    }

    @Test
    fun mensagemJaNaMinhaLingua_naoMostraTraducao() {
        assertFalse(NotifyLogic.needsTranslation("pt", "pt", "Olá", "Olá"))
        assertFalse(NotifyLogic.needsTranslation("pt-BR", "pt", "Oi tudo bem", "Oi, tudo bem"))
        assertTrue(NotifyLogic.needsTranslation("fr", "pt", "Bonjour", "Bom dia"))
        assertFalse(NotifyLogic.needsTranslation(null, "pt", "ok", "OK"))
    }
}
