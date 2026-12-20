package com.ekumbilab.conectar.translate

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import com.google.mlkit.nl.translate.Translator as MlKitTranslator

/**
 * Tradução no próprio telemóvel com o Google ML Kit.
 * Grátis, sem conta, funciona sem internet depois de descarregar cada idioma (~30 MB).
 * Não percebe tom nem contexto: é o motor de reserva.
 */
class OfflineTranslator(
    private val fallbackSourceLang: String = "pt",
) : Translator {

    private val languageId = LanguageIdentification.getClient()
    private val clients = mutableMapOf<Pair<String, String>, MlKitTranslator>()
    private val mutex = Mutex()

    override suspend fun translate(request: TranslationRequest): TranslationResult {
        val started = System.currentTimeMillis()
        val target = Languages.normalize(request.targetLang)
        val source = request.sourceLang?.let(Languages::normalize) ?: detect(request.text)

        val mlTarget = TranslateLanguage.fromLanguageTag(target)
            ?: throw LanguageNotSupportedOfflineException(target)
        val mlSource = TranslateLanguage.fromLanguageTag(source)
            ?: throw LanguageNotSupportedOfflineException(source)

        if (mlSource == mlTarget) {
            return TranslationResult(request.text, request.text, source, emptyList(), Engine.OFFLINE,
                System.currentTimeMillis() - started)
        }

        val forward = client(mlSource, mlTarget)
        val translated = forward.translate(request.text).await()
        val back = client(mlTarget, mlSource).translate(translated).await()

        return TranslationResult(
            translation = translated,
            backTranslation = back,
            detectedLang = source,
            notes = emptyList(),
            engine = Engine.OFFLINE,
            ms = System.currentTimeMillis() - started,
        )
    }

    private suspend fun detect(text: String): String {
        val tag = languageId.identifyLanguage(text).await()
        return if (tag == "und") fallbackSourceLang else Languages.normalize(tag)
    }

    private suspend fun client(source: String, target: String): MlKitTranslator = mutex.withLock {
        clients.getOrPut(source to target) {
            Translation.getClient(
                TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build()
            )
        }
    }.also { it.downloadModelIfNeeded(DownloadConditions.Builder().build()).await() }

    fun close() {
        clients.values.forEach { it.close() }
        clients.clear()
        languageId.close()
    }
}
