package com.ekumbilab.conectar.translate

/** Implementado pela Application do app; os módulos (teclado, notificações) pedem o motor aqui. */
interface TranslatorProvider {
    val translator: Translator
}
