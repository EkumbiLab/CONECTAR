# Conectar

Tradução de conversas de chat em tempo real, nos dois sentidos, em qualquer Android.

Este pacote contém o **dia 1** do plano de 7 dias: o servidor de tradução, o prompt, as regras do projecto (`CLAUDE.md`) e as frases de teste. O app Android começa no dia 2, criado no Android Studio e escrito com o Claude Code.

## 1. Pôr o servidor a correr no seu computador

Precisa do [Node.js 20 ou mais recente](https://nodejs.org).

```bash
cd server
npm install
cp .env.example .env        # depois edite o .env com a sua chave da Anthropic
npm test                    # 7 testes, todos devem passar
npm run dev                 # servidor em http://localhost:8080
```

Noutra janela do terminal, teste a qualidade e a velocidade com as 20 frases reais:

```bash
cd server
CONECTAR_APP_KEY=o-mesmo-valor-do-.env npm run frases
```

O fim mostra o tempo médio. **Meta: menos de 1 500 ms.**

## 2. Publicar o servidor (Google Cloud Run)

```bash
cd server
gcloud run deploy conectar-server --source . --region europe-west1 \
  --set-env-vars CONECTAR_MODEL=claude-haiku-5-5,FREE_DAILY_LIMIT=20 \
  --set-secrets ANTHROPIC_API_KEY=anthropic-key:latest,CONECTAR_APP_KEY=conectar-app-key:latest \
  --allow-unauthenticated
```

Guarde as duas chaves no Secret Manager antes (`anthropic-key` e `conectar-app-key`). A região `europe-west1` fica perto de Angola e da Europa; mais tarde pode juntar outras regiões.

## 3. Plano de 7 dias

| Dia | Entrega |
| --- | --- |
| 1 | Servidor + prompt + testes (este pacote). Contas: Play Console, Anthropic, GitHub |
| 2 | Projecto Android, módulo `core-translate` (cliente do servidor + ML Kit offline + cache) |
| 3 | Teclado tradutor (`feature-keyboard`) |
| 4 | Resposta pela notificação (`feature-notify`) + memória por contacto (`core-memory`) |
| 5 | Play Billing (Pro), limites, onboarding e permissões |
| 6 | Testes em 3 telemóveis, ícone, capturas, textos da loja, política de privacidade |
| 7 | AAB assinado → teste fechado (ou produção, se a conta permitir) |

## Segurança

- O ficheiro `.env` e as chaves de assinatura **nunca** vão para o GitHub (já estão no `.gitignore`).
- O servidor não guarda nem regista o texto das mensagens.
