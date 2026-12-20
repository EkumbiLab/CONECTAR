package com.ekumbilab.conectar.translate

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class RoutingTranslatorTest {

    private val req = TranslationRequest(text = "Bom dia", targetLang = "en")

    private fun fixed(engine: Engine) = object : Translator {
        var calls = 0
        override suspend fun translate(request: TranslationRequest): TranslationResult {
            calls++
            return TranslationResult("Good morning", "Bom dia", "pt", emptyList(), engine, 1)
        }
    }

    private fun failing(e: Exception) = object : Translator {
        override suspend fun translate(request: TranslationRequest): TranslationResult = throw e
    }

    @Test
    fun semNuvem_usaOffline() = runTest {
        val r = RoutingTranslator(null, fixed(Engine.OFFLINE)).translate(req)
        assertEquals(Engine.OFFLINE, r.engine)
    }

    @Test
    fun nuvemFunciona_naoChamaOffline() = runTest {
        val offline = fixed(Engine.OFFLINE)
        val r = RoutingTranslator(fixed(Engine.NUVEM), offline).translate(req)
        assertEquals(Engine.NUVEM, r.engine)
        assertEquals(0, offline.calls)
    }

    @Test
    fun servidorEmBaixo_passaParaOffline() = runTest {
        val r = RoutingTranslator(failing(CloudUnavailableException("503")), fixed(Engine.OFFLINE)).translate(req)
        assertEquals(Engine.OFFLINE, r.engine)
    }

    @Test
    fun semRede_passaParaOffline() = runTest {
        val r = RoutingTranslator(failing(IOException("sem rede")), fixed(Engine.OFFLINE)).translate(req)
        assertEquals(Engine.OFFLINE, r.engine)
    }

    @Test
    fun limiteDiario_naoEscondeOErro() = runTest {
        try {
            RoutingTranslator(failing(DailyLimitException(20)), fixed(Engine.OFFLINE)).translate(req)
            fail("devia lançar DailyLimitException")
        } catch (e: DailyLimitException) {
            assertEquals(20, e.limit)
        }
    }
}
