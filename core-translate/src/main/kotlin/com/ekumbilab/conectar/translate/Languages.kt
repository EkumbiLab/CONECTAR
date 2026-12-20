package com.ekumbilab.conectar.translate

/** Idiomas mostrados na interface. "offline" = o ML Kit traduz sem internet. */
data class Language(val code: String, val name: String, val offline: Boolean)

object Languages {
    // Códigos ISO 639-1 (ou 639-2/3 quando não há 639-1). Nomes no próprio idioma.
    val all: List<Language> = listOf(
        Language("pt", "Português", true),
        Language("en", "English", true),
        Language("fr", "Français", true),
        Language("es", "Español", true),
        Language("zh", "中文", true),
        Language("ar", "العربية", true),
        Language("ru", "Русский", true),
        Language("de", "Deutsch", true),
        Language("it", "Italiano", true),
        Language("hi", "हिन्दी", true),
        Language("ja", "日本語", true),
        Language("ko", "한국어", true),
        Language("tr", "Türkçe", true),
        Language("sw", "Kiswahili", true),
        Language("ln", "Lingála", false),
        Language("kmb", "Kimbundu", false),
        Language("umb", "Umbundu", false),
        Language("kg", "Kikongo", false),
        Language("yo", "Yorùbá", false),
        Language("ha", "Hausa", false),
    )

    private val byCode = all.associateBy { it.code }

    /** "pt-BR" → "pt", "zh-Hans" → "zh", "EN" → "en". */
    fun normalize(tag: String): String = tag.trim().lowercase().substringBefore('-').substringBefore('_')

    fun find(tag: String): Language? = byCode[normalize(tag)]

    fun isOffline(tag: String): Boolean = find(tag)?.offline == true
}
