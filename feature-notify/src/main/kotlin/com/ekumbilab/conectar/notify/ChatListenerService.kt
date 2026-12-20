package com.ekumbilab.conectar.notify

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.ekumbilab.conectar.memory.ContactLogic
import com.ekumbilab.conectar.memory.MemoryProvider
import com.ekumbilab.conectar.translate.Direction
import com.ekumbilab.conectar.translate.TranslationRequest
import com.ekumbilab.conectar.translate.TranslatorProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Lê as notificações SÓ do WhatsApp, WhatsApp Business, Messenger e Telegram,
 * traduz a mensagem recebida e mostra-a com o botão "Responder traduzido".
 * O texto nunca é registado em logs.
 */
class ChatListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var logic: NotifyLogic
    private lateinit var prefs: NotifyPrefs
    private lateinit var notifier: TranslationNotifier

    override fun onCreate() {
        super.onCreate()
        logic = NotifyLogic(packageName)
        prefs = NotifyPrefs(this)
        notifier = TranslationNotifier(this)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in ContactLogic.WHITELIST || !prefs.enabled) return
        val incoming = extract(sbn) ?: return
        if (!logic.shouldTranslate(incoming)) return

        val contactId = ContactLogic.contactId(incoming.app, incoming.conversation)
        findReplyAction(sbn.notification)?.let { ReplyRegistry.put(contactId, it) }

        val translator = (application as? TranslatorProvider)?.translator ?: return
        val memory = (application as? MemoryProvider)?.memory ?: return

        scope.launch {
            try {
                val myLang = prefs.myLanguage
                val context = memory.context(contactId)
                val result = translator.translate(
                    TranslationRequest(
                        text = incoming.text,
                        targetLang = myLang,
                        direction = Direction.RECEBIDA,
                        context = context,
                    )
                )
                val contact = memory.rememberIncoming(incoming.app, incoming.conversation, incoming.text, result.detectedLang)
                if (NotifyLogic.needsTranslation(result.detectedLang, myLang, incoming.text, result.translation)) {
                    notifier.showIncoming(contactId, incoming.conversation, contact.language, result.translation, incoming.text)
                }
            } catch (e: Exception) {
                // Silencioso: a notificação original continua visível na app de chat.
            }
        }
    }

    private fun extract(sbn: StatusBarNotification): IncomingMessage? {
        val n = sbn.notification
        val isSummary = n.flags and Notification.FLAG_GROUP_SUMMARY != 0
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        if (style != null) {
            val last = style.messages.lastOrNull { it.person != null && !it.text.isNullOrBlank() } ?: return null
            val sender = last.person?.name?.toString().orEmpty()
            val conversation = style.conversationTitle?.toString()?.takeIf { it.isNotBlank() } ?: sender
            return IncomingMessage(
                app = sbn.packageName,
                conversation = conversation,
                text = last.text.toString(),
                isGroup = style.isGroupConversation,
                isSummary = isSummary,
            )
        }
        val extras = n.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        return IncomingMessage(sbn.packageName, title, text, isGroup = false, isSummary = isSummary)
    }

    /** A ação de resposta da app original: a que tem um campo de texto livre. */
    private fun findReplyAction(n: Notification): ReplyTarget? {
        val actions = n.actions ?: return null
        for (action in actions) {
            val inputs = action.remoteInputs ?: continue
            if (inputs.any { it.allowFreeFormInput } && action.actionIntent != null) {
                return ReplyTarget(action.actionIntent, inputs)
            }
        }
        return null
    }
}
