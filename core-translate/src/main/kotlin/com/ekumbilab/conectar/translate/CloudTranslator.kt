package com.ekumbilab.conectar.translate

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Tradução com o Claude, através do servidor do Conectar (a chave da IA nunca está no app). */
class CloudTranslator(
    private val baseUrl: String,
    private val appKey: String,
    private val installId: String,
    private val plan: () -> String,
    private val http: OkHttpClient = defaultClient(),
) : Translator {

    override suspend fun translate(request: TranslationRequest): TranslationResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val body = json.encodeToString(WireRequest.serializer(), WireRequest.from(request, installId, plan()))
        val httpRequest = Request.Builder()
            .url(baseUrl.trimEnd('/') + "/v1/translate")
            .header("x-conectar-app-key", appKey)
            .post(body.toRequestBody(JSON))
            .build()

        val response = try {
            http.newCall(httpRequest).execute()
        } catch (e: IOException) {
            throw CloudUnavailableException("Sem ligação ao servidor", e)
        }
        response.use {
            val text = it.body?.string().orEmpty()
            when (it.code) {
                200 -> parseSuccess(text, System.currentTimeMillis() - started)
                429 -> throw DailyLimitException(parseLimit(text))
                else -> throw CloudUnavailableException("Servidor respondeu ${it.code}")
            }
        }
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
        internal val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

        internal fun parseSuccess(body: String, ms: Long): TranslationResult {
            val r = try {
                json.decodeFromString(WireResponse.serializer(), body)
            } catch (e: Exception) {
                throw CloudUnavailableException("Resposta do servidor inválida", e)
            }
            return TranslationResult(
                translation = r.translation,
                backTranslation = r.backTranslation.orEmpty(),
                detectedLang = r.detectedLang.orEmpty(),
                notes = r.notes.orEmpty(),
                engine = Engine.NUVEM,
                ms = ms,
                remainingToday = r.remaining,
            )
        }

        internal fun parseLimit(body: String): Int = try {
            json.decodeFromString(WireError.serializer(), body).limite ?: 20
        } catch (e: Exception) {
            20
        }
    }
}

@Serializable
internal data class WireContext(val from: String, val text: String)

@Serializable
internal data class WireRequest(
    val installId: String,
    val plan: String,
    val text: String,
    val targetLang: String,
    val sourceLang: String? = null,
    val tone: String,
    val direction: String,
    val context: List<WireContext>? = null,
    val glossary: Map<String, String>? = null,
) {
    companion object {
        fun from(r: TranslationRequest, installId: String, plan: String) = WireRequest(
            installId = installId,
            plan = plan,
            text = r.text,
            targetLang = r.targetLang,
            sourceLang = r.sourceLang,
            tone = r.tone.wire,
            direction = r.direction.wire,
            context = r.context.takeLast(20).map { WireContext(if (it.fromMe) "eu" else "contacto", it.text) }
                .ifEmpty { null },
            glossary = r.glossary.ifEmpty { null },
        )
    }
}

@Serializable
internal data class WireResponse(
    val translation: String,
    val backTranslation: String? = null,
    val detectedLang: String? = null,
    val notes: List<String>? = null,
    val remaining: Int? = null,
    @SerialName("cached") val cached: Boolean? = null,
)

@Serializable
internal data class WireError(val error: String? = null, val limite: Int? = null)
