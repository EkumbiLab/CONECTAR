package com.ekumbilab.conectar.notify

import com.ekumbilab.conectar.memory.ContactLogic
import com.ekumbilab.conectar.translate.Languages

/** Uma mensagem recebida, já extraída da notificação. */
data class IncomingMessage(
    val app: String,
    val conversation: String,
    val text: String,
    val isGroup: Boolean,
    val isSummary: Boolean,
)

/** Regras puras do leitor de notificações (testáveis sem Android). */
class NotifyLogic(private val ownPackage: String, private val dedupeSize: Int = 200) {

    private val seen = LinkedHashSet<String>()

    /** Decide se a mensagem deve ser traduzida. Regista-a para não traduzir duas vezes. */
    fun shouldTranslate(msg: IncomingMessage): Boolean {
        if (msg.app == ownPackage) return false
        if (msg.app !in ContactLogic.WHITELIST) return false
        if (msg.isSummary || msg.isGroup) return false // grupos ficam para a fase 3
        if (msg.conversation.isBlank() || msg.text.isBlank()) return false
        if (looksLikeSystemText(msg.text)) return false
        val key = "${msg.app}|${msg.conversation}|${msg.text}"
        synchronized(seen) {
            if (!seen.add(key)) return false
            if (seen.size > dedupeSize) seen.remove(seen.first())
        }
        return true
    }

    companion object {
        // Textos das apps que não são mensagens: "3 mensagens novas", "📷 Foto", "A verificar novas mensagens"…
        private val systemPatterns = listOf(
            Regex("^\\d+\\s+(new\\s+)?messages?(\\s+from\\s+\\d+\\s+chats?)?$", RegexOption.IGNORE_CASE),
            Regex("^\\d+\\s+mensage(m|ns)(\\s+novas?)?.*$", RegexOption.IGNORE_CASE),
            Regex("^(📷|🎥|🎤|📎|📄|🎵|📍|👤)\\s*\\S*$"),
            Regex("^(checking for new messages|a verificar novas mensagens|incoming voice call|chamada de voz)", RegexOption.IGNORE_CASE),
        )

        fun looksLikeSystemText(text: String): Boolean {
            val t = text.trim()
            return systemPatterns.any { it.containsMatchIn(t) }
        }

        /** A tradução só aparece se a mensagem não estiver já na língua do utilizador. */
        fun needsTranslation(detectedLang: String?, myLang: String, original: String, translated: String): Boolean {
            if (detectedLang != null && Languages.normalize(detectedLang) == Languages.normalize(myLang)) return false
            return !original.trim().equals(translated.trim(), ignoreCase = true)
        }
    }
}
