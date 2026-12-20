package com.ekumbilab.conectar.keyboard

import android.text.InputType

/**
 * Regra do projecto: o teclado NUNCA envia para tradução o texto de campos de
 * palavra-passe, PIN ou cartão.
 */
object FieldGuard {

    fun isSensitive(inputType: Int): Boolean {
        val cls = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        return when (cls) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            // Telefones e números puros (cartões, PIN sem variação) também não são mensagens.
            InputType.TYPE_CLASS_PHONE -> true
            else -> false
        }
    }

    /** Só campos de texto normais têm algo para traduzir. */
    fun isTranslatable(inputType: Int): Boolean =
        !isSensitive(inputType) && (inputType and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT
}
