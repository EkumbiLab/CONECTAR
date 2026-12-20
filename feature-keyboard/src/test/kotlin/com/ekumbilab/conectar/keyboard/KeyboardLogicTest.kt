package com.ekumbilab.conectar.keyboard

import android.text.InputType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardLogicTest {

    // ---- Proteção de campos ----

    @Test
    fun senhas_saoProtegidas() {
        val text = InputType.TYPE_CLASS_TEXT
        assertTrue(FieldGuard.isSensitive(text or InputType.TYPE_TEXT_VARIATION_PASSWORD))
        assertTrue(FieldGuard.isSensitive(text or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD))
        assertTrue(FieldGuard.isSensitive(text or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))
        assertTrue(FieldGuard.isSensitive(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD))
        assertTrue(FieldGuard.isSensitive(InputType.TYPE_CLASS_PHONE))
    }

    @Test
    fun mensagemDeChat_eTraduzivel() {
        val chat = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE
        assertFalse(FieldGuard.isSensitive(chat))
        assertTrue(FieldGuard.isTranslatable(chat))
    }

    @Test
    fun numerosEDatas_naoSaoTraduziveis() {
        assertFalse(FieldGuard.isTranslatable(InputType.TYPE_CLASS_NUMBER))
        assertFalse(FieldGuard.isTranslatable(InputType.TYPE_CLASS_DATETIME))
    }

    // ---- Layouts e acentos ----

    @Test
    fun letras_temCincoLinhasComCedilha() {
        val rows = KeyLayouts.rows(Page.LETTERS, shifted = false)
        assertEquals(5, rows.size)
        assertTrue(rows[2].contains(Key.Char("ç")))
    }

    @Test
    fun shift_poeMaiusculas() {
        val rows = KeyLayouts.rows(Page.LETTERS, shifted = true)
        assertTrue(rows[1].contains(Key.Char("Q")))
        // números não mudam
        assertTrue(rows[0].contains(Key.Char("1")))
    }

    @Test
    fun simbolos_naoTemShift() {
        val rows = KeyLayouts.rows(Page.SYMBOLS, shifted = true)
        assertTrue(rows[1].contains(Key.Char("@")))
        assertTrue(rows[3].any { it is Key.Action && it.special == Special.LETTERS })
    }

    @Test
    fun acentos_respeitamMaiusculas() {
        assertEquals(listOf("á", "à", "â", "ã", "ä"), KeyLayouts.accentsFor("a"))
        assertEquals(listOf("Ç"), KeyLayouts.accentsFor("C"))
        assertTrue(KeyLayouts.accentsFor("k").isEmpty())
    }

    @Test
    fun teclasEspeciais_estaoTodasNoLayout() {
        val specials = KeyLayouts.rows(Page.LETTERS, false).flatten()
            .filterIsInstance<Key.Action>().map { it.special }.toSet()
        assertTrue(specials.containsAll(listOf(Special.SHIFT, Special.BACKSPACE, Special.SYMBOLS,
            Special.SPACE, Special.ENTER, Special.NEXT_KEYBOARD)))
    }

    // ---- Texto do campo ----

    @Test
    fun textoDoCampo_juntaAntesEDepoisDoCursor() {
        val f = FieldText.of("Bom ", "dia")
        assertEquals("Bom dia", f.full)
        assertFalse(f.isBlank)
        assertTrue(FieldText.of(null, "  ").isBlank)
    }
}
