package com.ekumbilab.conectar.translate

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

class QuotaTranslatorTest {

    private val req = TranslationRequest(text = "Olá", targetLang = "en")
    private var day = "2026-12-20"
    private var unlimited = false
    private var fail = false

    private val inner = object : Translator {
        var calls = 0
        override suspend fun translate(request: TranslationRequest): TranslationResult {
            calls++
            if (fail) throw CloudUnavailableException("falhou")
            return TranslationResult("Hello", "Olá", "pt", emptyList(), Engine.OFFLINE, 1)
        }
    }
    private val counter = InMemoryDailyCounter()
    private val quota = QuotaTranslator(inner, counter, { unlimited }, limit = 3, today = { day })

    @Test
    fun gratis_paraNoLimite() = runTest {
        repeat(3) { quota.translate(req) }
        try {
            quota.translate(req)
            fail("devia parar no limite")
        } catch (e: DailyLimitException) {
            assertEquals(3, e.limit)
        }
        assertEquals(3, inner.calls)
    }

    @Test
    fun restantes_desceACadaTraducao() = runTest {
        assertEquals(2, quota.translate(req).remainingToday)
        assertEquals(1, quota.translate(req).remainingToday)
        assertEquals(1, quota.remainingToday())
    }

    @Test
    fun novoDia_recomeca() = runTest {
        repeat(3) { quota.translate(req) }
        day = "2026-12-21"
        assertEquals(2, quota.translate(req).remainingToday)
    }

    @Test
    fun proOuTeste_semLimite() = runTest {
        unlimited = true
        repeat(10) { quota.translate(req) }
        assertEquals(10, inner.calls)
        assertNull(quota.remainingToday())
        assertEquals(0, counter.count(day))
    }

    @Test
    fun falhas_naoGastamOLimite() = runTest {
        fail = true
        repeat(5) { runCatching { quota.translate(req) } }
        assertEquals(0, counter.count(day))
    }
}
