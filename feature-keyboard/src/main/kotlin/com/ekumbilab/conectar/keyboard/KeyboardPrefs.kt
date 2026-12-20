package com.ekumbilab.conectar.keyboard

import android.content.Context
import com.ekumbilab.conectar.translate.Languages
import com.ekumbilab.conectar.translate.Tone

/** Idioma de destino e tom escolhidos no teclado, guardados entre utilizações. */
class KeyboardPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("conectar_teclado", Context.MODE_PRIVATE)

    var targetLang: String
        get() = prefs.getString("alvo", "en") ?: "en"
        set(value) = prefs.edit().putString("alvo", Languages.normalize(value)).apply()

    var tone: Tone
        get() = runCatching { Tone.valueOf(prefs.getString("tom", Tone.NEUTRO.name)!!) }.getOrDefault(Tone.NEUTRO)
        set(value) = prefs.edit().putString("tom", value.name).apply()
}
