package com.ekumbilab.conectar.billing

import android.content.Context
import com.ekumbilab.conectar.translate.DailyCounter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Plan(val wire: String) { GRATIS("gratis"), PRO("pro") }

/** O plano atual. Com o teste total ligado, todos são Pro. */
class PlanState(private val testeTotal: Boolean) {
    private val purchased = MutableStateFlow(false)
    val hasPurchase: StateFlow<Boolean> = purchased.asStateFlow()

    val isTestMode: Boolean get() = testeTotal

    val plan: Plan get() = if (testeTotal || purchased.value) Plan.PRO else Plan.GRATIS

    fun isUnlimited(): Boolean = plan == Plan.PRO

    internal fun setPurchased(active: Boolean) {
        purchased.value = active
    }
}

/** Contador de traduções por dia, guardado no telemóvel. Só guarda o dia de hoje. */
class PrefsDailyCounter(context: Context) : DailyCounter {
    private val prefs = context.getSharedPreferences("conectar_uso", Context.MODE_PRIVATE)

    override fun count(day: String): Int = if (prefs.getString("dia", null) == day) prefs.getInt("total", 0) else 0

    override fun increment(day: String) {
        prefs.edit().putString("dia", day).putInt("total", count(day) + 1).apply()
    }
}
