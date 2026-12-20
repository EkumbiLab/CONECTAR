# Regras do kotlinx.serialization para os modelos do servidor
-keepclassmembers class com.ekumbilab.conectar.translate.** {
    *** Companion;
}
-keepclasseswithmembers class com.ekumbilab.conectar.translate.** {
    kotlinx.serialization.KSerializer serializer(...);
}
