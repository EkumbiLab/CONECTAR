package com.ekumbilab.conectar.keyboard

/** Teclas especiais. As outras teclas escrevem o próprio texto. */
enum class Special { SHIFT, BACKSPACE, SYMBOLS, LETTERS, SPACE, ENTER, NEXT_KEYBOARD }

sealed class Key {
    data class Char(val text: String) : Key()
    data class Action(val special: Special, val label: String, val weight: Float = 1.5f) : Key()
}

enum class Page { LETTERS, SYMBOLS }

object KeyLayouts {

    private val letterRows = listOf(
        "1234567890",
        "qwertyuiop",
        "asdfghjklç",
        "zxcvbnm",
    )

    private val symbolRows = listOf(
        "1234567890",
        "@#€$%&-+()",
        "*\"':;!?/_=",
        ",.~<>[]",
    )

    /** Acentos que aparecem ao manter a tecla premida (português, francês, espanhol). */
    private val accents: Map<String, List<String>> = mapOf(
        "a" to listOf("á", "à", "â", "ã", "ä"),
        "e" to listOf("é", "è", "ê", "ë"),
        "i" to listOf("í", "ì", "î", "ï"),
        "o" to listOf("ó", "ò", "ô", "õ", "ö"),
        "u" to listOf("ú", "ù", "û", "ü"),
        "c" to listOf("ç"),
        "n" to listOf("ñ"),
        "?" to listOf("¿"),
        "!" to listOf("¡"),
    )

    fun rows(page: Page, shifted: Boolean): List<List<Key>> {
        val source = if (page == Page.LETTERS) letterRows else symbolRows
        val charRows = source.map { row ->
            row.map { c -> Key.Char(applyShift(c.toString(), shifted && page == Page.LETTERS)) }
        }
        val row3 = buildList<Key> {
            add(
                if (page == Page.LETTERS) Key.Action(Special.SHIFT, if (shifted) "⬆" else "⇧")
                else Key.Action(Special.LETTERS, "ABC")
            )
            addAll(charRows[3])
            add(Key.Action(Special.BACKSPACE, "⌫"))
        }
        val bottom = listOf(
            if (page == Page.LETTERS) Key.Action(Special.SYMBOLS, "?123") else Key.Action(Special.LETTERS, "ABC"),
            Key.Action(Special.NEXT_KEYBOARD, "🌐", 1f),
            Key.Char(","),
            Key.Action(Special.SPACE, " ", 4.5f),
            Key.Char("."),
            Key.Action(Special.ENTER, "↵"),
        )
        return listOf(charRows[0], charRows[1], charRows[2], row3, bottom)
    }

    fun applyShift(text: String, shifted: Boolean): String = if (shifted) text.uppercase() else text

    /** Variantes com acento de uma tecla, respeitando maiúsculas. Vazio = sem variantes. */
    fun accentsFor(text: String): List<String> {
        val base = accents[text.lowercase()] ?: return emptyList()
        val upper = text != text.lowercase()
        return base.map { if (upper) it.uppercase() else it }
    }
}
