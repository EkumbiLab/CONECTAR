package com.ekumbilab.conectar.translate

/** Tom pedido pelo utilizador. Os nomes coincidem com os do servidor. */
enum class Tone(val wire: String) {
    NEUTRO("neutro"), FORMAL("formal"), CASUAL("casual"), CARINHOSO("carinhoso"), COMERCIAL("comercial")
}

/** RECEBIDA = mensagem do contacto para o utilizador; ENVIADA = resposta do utilizador. */
enum class Direction(val wire: String) { RECEBIDA("recebida"), ENVIADA("enviada") }

data class ContextMessage(val fromMe: Boolean, val text: String)

data class TranslationRequest(
    val text: String,
    val targetLang: String,
    val sourceLang: String? = null,
    val tone: Tone = Tone.NEUTRO,
    val direction: Direction = Direction.ENVIADA,
    val context: List<ContextMessage> = emptyList(),
    val glossary: Map<String, String> = emptyMap(),
)

enum class Engine { NUVEM, OFFLINE }

data class TranslationResult(
    val translation: String,
    val backTranslation: String,
    val detectedLang: String,
    val notes: List<String>,
    val engine: Engine,
    val ms: Long,
    val remainingToday: Int? = null,
)

interface Translator {
    suspend fun translate(request: TranslationRequest): TranslationResult
}

/** O servidor ou a rede falharam: o roteador passa para a tradução offline. */
class CloudUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** O plano grátis chegou às 20 traduções do dia. */
class DailyLimitException(val limit: Int) : Exception("Limite diário de $limit traduções atingido")

/** O par de idiomas não existe no ML Kit (ex.: lingala). Só a nuvem traduz. */
class LanguageNotSupportedOfflineException(val lang: String) :
    Exception("Idioma sem tradução offline: $lang")
