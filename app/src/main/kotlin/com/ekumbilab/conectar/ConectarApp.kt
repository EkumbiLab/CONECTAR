package com.ekumbilab.conectar

import android.app.Application
import android.content.Context
import com.ekumbilab.conectar.billing.BillingManager
import com.ekumbilab.conectar.billing.PlanState
import com.ekumbilab.conectar.billing.PrefsDailyCounter
import com.ekumbilab.conectar.memory.ContactMemory
import com.ekumbilab.conectar.memory.MemoryProvider
import com.ekumbilab.conectar.translate.CloudTranslator
import com.ekumbilab.conectar.translate.OfflineTranslator
import com.ekumbilab.conectar.translate.QuotaTranslator
import com.ekumbilab.conectar.translate.RoutingTranslator
import com.ekumbilab.conectar.translate.Translator
import com.ekumbilab.conectar.translate.TranslatorProvider
import java.util.UUID

class ConectarApp : Application(), TranslatorProvider, MemoryProvider {

    /** Aberta só quando é precisa (a primeira mensagem ou o ecrã de contactos). */
    override val memory: ContactMemory by lazy { ContactMemory.open(this) }

    override lateinit var translator: Translator

    /** Pro desbloqueado para todos enquanto o teste total estiver ligado (app/build.gradle.kts). */
    val planState = PlanState(testeTotal = BuildConfig.TESTE_TOTAL)
    lateinit var billing: BillingManager
        private set
    lateinit var quota: QuotaTranslator
        private set

    override fun onCreate() {
        super.onCreate()
        billing = BillingManager(this, planState).also { it.connect() }

        val cloud = if (BuildConfig.SERVER_URL.isNotBlank() && BuildConfig.APP_KEY.isNotBlank()) {
            CloudTranslator(
                baseUrl = BuildConfig.SERVER_URL,
                appKey = BuildConfig.APP_KEY,
                installId = installId(this),
                plan = { planState.plan.wire },
            )
        } else {
            null // Parte 1: sem IA, tudo offline
        }
        quota = QuotaTranslator(
            inner = RoutingTranslator(cloud, OfflineTranslator()),
            counter = PrefsDailyCounter(this),
            isUnlimited = planState::isUnlimited,
        )
        translator = quota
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
