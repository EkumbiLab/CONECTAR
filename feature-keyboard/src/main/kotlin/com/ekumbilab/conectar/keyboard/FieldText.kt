package com.ekumbilab.conectar.keyboard

/** O texto do campo, partido em antes e depois do cursor, para ser trocado de uma vez. */
data class FieldText(val before: String, val after: String) {
    val full: String get() = before + after
    val isBlank: Boolean get() = full.isBlank()

    companion object {
        fun of(before: CharSequence?, after: CharSequence?) =
            FieldText(before?.toString().orEmpty(), after?.toString().orEmpty())
    }
}
