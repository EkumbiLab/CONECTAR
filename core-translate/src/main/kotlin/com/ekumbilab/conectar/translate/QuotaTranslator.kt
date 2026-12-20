package com.ekumbilab.conectar.translate

import java.time.LocalDate
import java.time.ZoneId

/** Guarda quantas traduções o utilizador fez em cada dia. */
interface DailyCounter {
    fun count(day: String): Int
    fun increment(day: String)
}

/** Contador em memória (testes). A versão real guarda nas preferências do telemóvel. */
class InMemoryDailyCounter : DailyCounter {
    private val counts = mutableMapOf<String, Int>()
    override fun count(day: String) = counts[day] ?: 0
    override fun increment(day: String) { counts[day] = count(day) + 1 }
}

/**
 * Aplica o limite do plano grátis (20 traduções por dia) a todos os motores.
 * Pro, Negócios e o modo de teste total não têm limite.
 */
class QuotaTranslator(
    private val inner: Translator,
    private val counter: DailyCounter,
    private val isUnlimited: () -> Boolean,
    private val limit: Int = FREE_DAILY_LIMIT,
    private val today: () -> String = { LocalDate.now(ZoneId.systemDefault()).toString() },
) : Translator {

    override suspend fun translate(request: TranslationRequest): TranslationResult {
        if (isUnlimited()) return inner.translate(request)
        val day = today()
        if (counter.count(day) >= limit) throw DailyLimitException(limit)
        val result = inner.translate(request)
        counter.increment(day) // só conta traduções que deram certo
        return result.copy(remainingToday = (limit - counter.count(day)).coerceAtLeast(0))
    }

    fun remainingToday(): Int? = if (isUnlimited()) null else (limit - counter.count(today())).coerceAtLeast(0)

    companion object {
        const val FREE_DAILY_LIMIT = 20
    }
}
