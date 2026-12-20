package com.ekumbilab.conectar.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.ekumbilab.conectar.translate.Languages

/** Mostra a notificação do Conectar: tradução, original e o botão "Responder traduzido". */
internal class TranslationNotifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    init {
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.nt_canal), NotificationManager.IMPORTANCE_HIGH)
            .apply { description = context.getString(R.string.nt_canal_desc) }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    fun showIncoming(contactId: String, name: String, contactLang: String?, translation: String, original: String) {
        val langName = contactLang?.let { Languages.find(it)?.name ?: it }
        val title = if (langName != null) "$name · $langName" else name

        val replyInput = RemoteInput.Builder(ReplyReceiver.KEY_TEXT)
            .setLabel(context.getString(R.string.nt_responder_dica))
            .build()
        val replyIntent = Intent(context, ReplyReceiver::class.java)
            .setPackage(context.packageName)
            .putExtra(ReplyReceiver.EXTRA_CONTACT, contactId)
            .putExtra(ReplyReceiver.EXTRA_NAME, name)
        val replyPending = PendingIntent.getBroadcast(
            context, contactId.hashCode(), replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        val replyAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send, context.getString(R.string.nt_responder), replyPending,
        ).addRemoteInput(replyInput).setAllowGeneratedReplies(false).build()

        val text = "$translation\n\n${context.getString(R.string.nt_original, original)}"
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title)
            .setContentText(translation)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .addAction(replyAction)
            .build()
        post(contactId, notification)
    }

    fun showStatus(contactId: String, name: String, message: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(name)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .build()
        post(contactId, notification)
    }

    private fun post(contactId: String, notification: android.app.Notification) {
        try {
            manager.notify(TAG, contactId.hashCode(), notification)
        } catch (e: SecurityException) {
            // Sem a permissão de notificações (Android 13+): o ecrã do app pede-a.
        }
    }

    companion object {
        const val CHANNEL = "traducoes"
        private const val TAG = "conectar"
    }
}
