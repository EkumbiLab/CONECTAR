# Respostas para o formulário "Segurança dos dados" (Play Console)

Play Console > Conteúdo da app > Segurança dos dados. Estas respostas valem para a versão com tradução por IA ativa; com tradução só offline, nenhum dado sai do telemóvel.

## Recolha e partilha

| Pergunta | Resposta |
| --- | --- |
| A app recolhe ou partilha dados do utilizador? | **Sim** |
| Todos os dados são encriptados em trânsito? | **Sim** (HTTPS) |
| O utilizador pode pedir a eliminação dos dados? | **Sim** (esquecer contacto no app; pedido por e-mail; desinstalar apaga tudo) |

## Tipos de dados

| Tipo de dados (categoria da Google) | Recolhido? | Partilhado? | Opcional? | Finalidade | Notas |
| --- | --- | --- | --- | --- | --- |
| Mensagens > Outras mensagens na app | Sim, processado de forma efémera | Sim, com a Anthropic, só para executar a tradução (prestador de serviço) | Sim (só com IA ativa e quando o utilizador traduz) | Funcionalidade da app | Não é guardado no servidor |
| Identificadores do dispositivo ou outros | Sim (identificador anónimo da instalação) | Não | Não | Funcionalidade da app (limite diário) | Gerado ao acaso, não identifica a pessoa |
| Informações financeiras > Histórico de compras | Não: a compra é processada pela Google Play | — | — | — | O app só recebe o estado da assinatura |

Marque "processado de forma efémera" para as mensagens: o texto é usado apenas em memória para devolver a tradução.

Pela regra da Google, a transferência para um prestador de serviço que trata os dados em nome do programador (a Anthropic, para a tradução) **não conta como partilha**. Se a Play Console pedir, indique "Não" em partilha para Mensagens e mantenha "Recolhido: Sim, efémero".

## Declarações de permissões sensíveis

| Permissão | Justificação a colar |
| --- | --- |
| Acesso às notificações (NotificationListenerService) | O Conectar lê apenas as notificações do WhatsApp, WhatsApp Business, Messenger e Telegram para traduzir mensagens recebidas e permitir responder traduzido a partir da notificação. É a funcionalidade principal da app. Todas as outras apps são ignoradas. |
| Serviço de método de entrada (teclado) | O teclado Conectar permite escrever na língua do utilizador e traduzir a mensagem antes de a enviar. O texto só é traduzido quando o utilizador toca em "Traduzir"; campos de senha, PIN e cartão nunca são lidos. |
| POST_NOTIFICATIONS | Mostrar a tradução de cada mensagem recebida e o botão "Responder traduzido". |

Grave um vídeo curto (30–60 s) no telemóvel a mostrar: dar acesso às notificações → chega mensagem em inglês → notificação traduzida → Responder traduzido. A Google costuma pedi-lo para o acesso às notificações.
