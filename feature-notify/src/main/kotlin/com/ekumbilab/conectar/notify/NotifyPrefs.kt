package com.ekumbilab.conectar.notify

import android.content.Context
import com.ekumbilab.conectar.translate.Languages
import java.util.Locale

/** A língua do utilizador: as mensagens recebidas são traduzidas para ela. */
class NotifyPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("conectar_notificacoes", Context.MODE_PRIVATE)

    var myLanguage: String
        get() = prefs.getString("minha_lingua", null) ?: Languages.normalize(Locale.getDefault().language).ifBlank { "pt" }
        set(value) = prefs.edit().putString("minha_lingua", Languages.normalize(value)).apply()

    var enabled: Boolean
        get() = prefs.getBoolean("ativo", true)
        set(value) = prefs.edit().putBoolean("ativo", value).apply()
}
