package com.ekumbilab.conectar.translate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguagesTest {
    @Test
    fun normaliza_regiaoEScript() {
        assertEquals("pt", Languages.normalize("pt-BR"))
        assertEquals("zh", Languages.normalize("zh_Hans"))
        assertEquals("en", Languages.normalize(" EN "))
    }

    @Test
    fun linguasAfricanas_soNaNuvem() {
        assertFalse(Languages.isOffline("ln"))
        assertFalse(Languages.isOffline("kmb"))
        assertTrue(Languages.isOffline("sw"))
        assertTrue(Languages.isOffline("pt-PT"))
    }

    @Test
    fun codigoDesconhecido_devolveNulo() {
        assertNull(Languages.find("xx"))
    }

    @Test
    fun codigosSaoUnicos() {
        assertEquals(Languages.all.size, Languages.all.map { it.code }.toSet().size)
    }
}
