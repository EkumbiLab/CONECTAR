# Conectar — regras do projecto

O Conectar é um app Android que traduz conversas de chat (WhatsApp, Messenger, Telegram) em tempo real, nos dois sentidos. O objetivo: duas pessoas conversam, cada uma na sua língua, sem copiar e colar.

## MVP (versão 1.0, 7 dias)

1. **Teclado tradutor (feature-keyboard):** o utilizador escreve na sua língua, toca "Traduzir", o texto do campo é substituído pela tradução; a retrotradução aparece por baixo.
2. **Resposta pela notificação (feature-notify):** lê as notificações das apps de chat ativadas, mostra o original + tradução, e responde traduzido pela resposta direta (RemoteInput).
3. **Memória por contacto (core-memory):** idioma, tom e glossário por contacto, cifrados no telemóvel.
4. **Plano Pro (app):** Google Play Billing, US$ 1,99/mês ou US$ 14,99/ano; grátis = 20 traduções/dia.

Fora do MVP (não implementar agora): sobreposição/AccessibilityService, áudios, grupos, imagens, iOS.

## Stack

- Kotlin, Jetpack Compose, minSdk 28, targetSdk o mais recente exigido pela Play Store.
- Módulos: `app`, `core-translate`, `core-memory`, `feature-keyboard`, `feature-notify`.
- Room + SQLCipher para dados locais. Google ML Kit Translation para o modo offline.
- Servidor em `server/` (Node 20+, TypeScript, Hono). A chave da Anthropic vive SÓ no servidor.

## API do servidor

`POST /v1/translate` com cabeçalho `x-conectar-app-key`.
Corpo: `installId, plan, text, targetLang, sourceLang?, tone?, direction ("recebida"|"enviada"), context?[{from:"eu"|"contacto", text}], glossary?`.
Resposta: `translation, backTranslation, detectedLang, notes[], cached, remaining, ms`.
Erros: 401 chave errada · 400 pedido inválido · 429 `limite_diario` · 502/503 `usarOffline: true` → o app traduz com ML Kit.

## Regras de código

- Nada de dados de chat guardados no servidor; nada de logs com o texto das mensagens.
- O teclado NUNCA envia texto de campos de palavra-passe, PIN ou cartão (`InputType` de password/number-password).
- Só ler notificações dos pacotes na lista branca: `com.whatsapp`, `com.whatsapp.w4b`, `com.facebook.orca`, `org.telegram.messenger`.
- Textos da interface em `strings.xml`, primeiro em português, inglês e francês.
- Cada função nova vem com teste unitário. Correr os testes antes de cada commit.
- Commits pequenos, mensagens em português.
