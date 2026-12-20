package com.ekumbilab.conectar.translate

import java.io.IOException

/**
 * Usa a nuvem (Claude) quando existe; se falhar, passa sozinho para o offline (ML Kit).
 * Na Parte 1 (sem IA) o `cloud` é nulo e tudo corre offline.
 */
class RoutingTranslator(
    private val cloud: Translator?,
    private val offline: Translator,
) : Translator {

    override suspend fun translate(request: TranslationRequest): TranslationResult {
        if (cloud == null) return offline.translate(request)
        return try {
            cloud.translate(request)
        } catch (e: DailyLimitException) {
            throw e // a interface mostra o ecrã do Pro
        } catch (e: CloudUnavailableException) {
            offline.translate(request)
        } catch (e: IOException) {
            offline.translate(request)
        }
    }
}
