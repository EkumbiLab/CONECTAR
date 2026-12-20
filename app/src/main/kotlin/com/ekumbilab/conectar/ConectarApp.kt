package com.ekumbilab.conectar

import android.app.Application
import android.content.Context
import com.ekumbilab.conectar.memory.ConectarDatabase
import com.ekumbilab.conectar.memory.ContactMemory
import com.ekumbilab.conectar.memory.MemoryProvider
import com.ekumbilab.conectar.translate.CloudTranslator
import com.ekumbilab.conectar.translate.OfflineTranslator
import com.ekumbilab.conectar.translate.RoutingTranslator
import com.ekumbilab.conectar.translate.Translator
import com.ekumbilab.conectar.translate.TranslatorProvider
import java.util.UUID

class ConectarApp : Application(), TranslatorProvider, MemoryProvider {

    /** Aberta só quando é precisa (a primeira mensagem ou o ecrã de contactos). */
    override val memory: ContactMemory by lazy { ContactMemory(ConectarDatabase.get(this).dao()) }

    override lateinit var translator: Translator

    override fun onCreate() {
        super.onCreate()
        val cloud = if (BuildConfig.SERVER_URL.isNotBlank() && BuildConfig.APP_KEY.isNotBlank()) {
            CloudTranslator(
                baseUrl = BuildConfig.SERVER_URL,
                appKey = BuildConfig.APP_KEY,
                installId = installId(this),
                plan = { "gratis" }, // TODO(dia 5): vem do Play Billing
            )
        } else {
            null // Parte 1: sem IA, tudo offline
        }
        translator = RoutingTranslator(cloud, OfflineTranslator())
    }

    companion object {
        /** Identificador anónimo desta instalação (não identifica a pessoa). */
        fun installId(context: Context): String {
            val prefs = context.getSharedPreferences("conectar", MODE_PRIVATE)
            return prefs.getString("install_id", null) ?: UUID.randomUUID().toString().also {
                prefs.edit().putString("install_id", it).apply()
            }
        }
    }
}
