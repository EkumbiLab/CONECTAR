package com.ekumbilab.conectar.translate

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class CloudTranslatorTest {

    private lateinit var server: MockWebServer
    private lateinit var translator: CloudTranslator

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        translator = CloudTranslator(server.url("/").toString(), "chave-teste", "instalacao-123", { "gratis" })
    }

    @After
    fun tearDown() = server.shutdown()

    private val req = TranslationRequest(
        text = "Sim, pode ser às 15h.",
        targetLang = "en",
        tone = Tone.FORMAL,
        context = listOf(ContextMessage(fromMe = false, text = "Can we meet tomorrow?")),
    )

    @Test
    fun sucesso_leTraducaoERestantes() = runTest {
        server.enqueue(MockResponse().setBody(
            """{"translation":"Yes, 3 pm works.","backTranslation":"Sim, 15h serve.","detectedLang":"pt","notes":[],"cached":false,"remaining":17,"ms":800}"""
        ))
        val r = translator.translate(req)
        assertEquals("Yes, 3 pm works.", r.translation)
        assertEquals(Engine.NUVEM, r.engine)
        assertEquals(17, r.remainingToday)

        val sent = server.takeRequest()
        assertEquals("chave-teste", sent.getHeader("x-conectar-app-key"))
        val body = sent.body.readUtf8()
        assertTrue(body.contains("\"tone\":\"formal\""))
        assertTrue(body.contains("\"from\":\"contacto\""))
        assertTrue(body.contains("\"direction\":\"enviada\""))
    }

    @Test
    fun planoPro_restantesNulo() = runTest {
        server.enqueue(MockResponse().setBody("""{"translation":"Hi","remaining":null}"""))
        assertEquals(null, translator.translate(req).remainingToday)
    }

    @Test
    fun limite429_lancaDailyLimit() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":"limite_diario","limite":20}"""))
        try {
            translator.translate(req)
            fail("devia lançar")
        } catch (e: DailyLimitException) {
            assertEquals(20, e.limit)
        }
    }

    @Test
    fun erro503_lancaCloudUnavailable() = runTest {
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"usarOffline":true}"""))
        try {
            translator.translate(req)
            fail("devia lançar")
        } catch (e: CloudUnavailableException) {
            // esperado
        }
    }

    @Test
    fun jsonInvalido_lancaCloudUnavailable() = runTest {
        server.enqueue(MockResponse().setBody("<html>erro</html>"))
        try {
            translator.translate(req)
            fail("devia lançar")
        } catch (e: CloudUnavailableException) {
            // esperado
        }
    }
}
