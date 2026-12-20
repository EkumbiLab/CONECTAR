package com.ekumbilab.conectar.notify

import android.app.PendingIntent
import android.app.RemoteInput
import java.util.concurrent.ConcurrentHashMap

/** A ação "Responder" da notificação original (WhatsApp, Telegram…), guardada por contacto. */
data class ReplyTarget(val actionIntent: PendingIntent, val remoteInputs: Array<RemoteInput>) {
    override fun equals(other: Any?) = other is ReplyTarget && other.actionIntent == actionIntent
    override fun hashCode() = actionIntent.hashCode()
}

object ReplyRegistry {
    private val targets = ConcurrentHashMap<String, ReplyTarget>()

    fun put(contactId: String, target: ReplyTarget) {
        targets[contactId] = target
    }

    fun get(contactId: String): ReplyTarget? = targets[contactId]

    fun remove(contactId: String) {
        targets.remove(contactId)
    }
}
