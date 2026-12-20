package com.ekumbilab.conectar.notify

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.app.RemoteInput
import com.ekumbilab.conectar.memory.ContactLogic
import com.ekumbilab.conectar.memory.MemoryProvider
import com.ekumbilab.conectar.translate.Direction
import com.ekumbilab.conectar.translate.TranslationRequest
import com.ekumbilab.conectar.translate.TranslatorProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Recebe a resposta escrita na língua do utilizador, traduz para a língua do contacto
 * e envia-a pela ação "Responder" da app original (WhatsApp, Telegram…).
 */
class ReplyReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val contactId = intent.getStringExtra(EXTRA_CONTACT) ?: return
        val name = intent.getStringExtra(EXTRA_NAME).orEmpty()
        val typed = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_TEXT)?.toString()
        if (typed.isNullOrBlank()) return

        val app = context.applicationContext
        val translator = (app as? TranslatorProvider)?.translator ?: return
        val memory = (app as? MemoryProvider)?.memory ?: return
        val notifier = TranslationNotifier(app)
        val pending = goAsync()

        scope.launch {
            try {
                val target = ReplyRegistry.get(contactId)
                if (target == null) {
                    notifier.showStatus(contactId, name, app.getString(R.string.nt_abrir_chat))
                    return@launch
                }
                val contact = memory.contact(contactId)
                val result = translator.translate(
                    TranslationRequest(
                        text = typed,
                        targetLang = contact?.language ?: "en",
                        sourceLang = NotifyPrefs(app).myLanguage,
                        tone = ContactLogic.toneOf(contact?.tone ?: "NEUTRO"),
                        direction = Direction.ENVIADA,
                        context = memory.context(contactId),
                        glossary = ContactLogic.decodeGlossary(contact?.glossaryJson ?: "{}"),
                    )
                )
                send(app, target, result.translation)
                memory.rememberOutgoing(contactId, result.translation)
                val status = if (result.backTranslation.isNotBlank()) {
                    app.getString(R.string.nt_enviado_retro, result.translation, result.backTranslation)
                } else {
                    app.getString(R.string.nt_enviado, result.translation)
                }
                notifier.showStatus(contactId, name, status)
            } catch (e: PendingIntent.CanceledException) {
                ReplyRegistry.remove(contactId)
                notifier.showStatus(contactId, name, app.getString(R.string.nt_abrir_chat))
            } catch (e: Exception) {
                notifier.showStatus(contactId, name, app.getString(R.string.nt_erro))
            } finally {
                pending.finish()
            }
        }
    }

    /** Preenche o campo de resposta da app original com a tradução e dispara o envio. */
    private fun send(context: Context, target: ReplyTarget, text: String) {
        val fill = Intent()
        val results = Bundle()
        target.remoteInputs.forEach { results.putCharSequence(it.resultKey, text) }
        android.app.RemoteInput.addResultsToIntent(target.remoteInputs, fill, results)
        target.actionIntent.send(context, 0, fill)
    }

    companion object {
        const val KEY_TEXT = "conectar_resposta"
        const val EXTRA_CONTACT = "contacto"
        const val EXTRA_NAME = "nome"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
