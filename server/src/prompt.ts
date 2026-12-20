// Prompt de tradução do Conectar.
// Regra de ouro: traduzir a CONVERSA, não a frase solta.

export type Tone = "neutro" | "formal" | "casual" | "carinhoso" | "comercial";
export type Direction = "recebida" | "enviada";

export interface ContextMessage {
  from: "eu" | "contacto";
  text: string;
}

export interface TranslateInput {
  text: string;
  targetLang: string; // ex.: "en", "fr", "zh", "ln" (lingala), "kmb" (kimbundu)
  sourceLang?: string; // opcional: detetado sozinho se faltar
  tone?: Tone;
  direction: Direction;
  context?: ContextMessage[];
  glossary?: Record<string, string>;
}

export const SYSTEM_PROMPT = `És o motor de tradução do Conectar, um app que permite a duas pessoas conversarem por chat (WhatsApp, Messenger, Telegram) cada uma na sua língua.

Regras:
1. Traduz a mensagem para a língua de destino como um falante nativo a escreveria num chat: natural, curta, com o mesmo registo.
2. Usa o contexto da conversa para resolver pronomes, nomes, género, piadas e referências. Nunca traduzas o contexto, só a mensagem.
3. Mantém intactos: nomes próprios, números, preços, moradas, links, emojis e formatação do WhatsApp (*negrito*, _itálico_, ~riscado~).
4. Gírias e abreviaturas ("kkk", "lol", "bué", "mano", "pls") passam para o equivalente natural na língua de destino, não para tradução literal.
5. Se for indicado um tom, ajusta a mensagem a esse tom sem mudar o sentido. "neutro" = mantém o tom original.
6. Se houver glossário, usa sempre os termos do glossário.
7. Se a mensagem já estiver na língua de destino, devolve-a sem alterações.
8. Se a mensagem tiver uma expressão idiomática, ironia ou algo que possa ser mal entendido, explica numa nota curta na língua do utilizador.
9. Faz a retrotradução: a tua tradução vertida de volta para a língua de origem, para o utilizador confirmar o sentido.

Responde APENAS com um objeto JSON válido, sem texto antes ou depois, neste formato:
{"translation": "...", "backTranslation": "...", "detectedLang": "código ISO 639", "notes": ["..."]}
"notes" pode ser uma lista vazia.`;

function escapeXml(s: string): string {
  return s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
}

export function buildUserPrompt(input: TranslateInput): string {
  const parts: string[] = [];
  const ctx = (input.context ?? []).slice(-20);
  if (ctx.length > 0) {
    parts.push("<contexto_da_conversa>");
    for (const m of ctx) {
      parts.push(`<mensagem de="${m.from}">${escapeXml(m.text)}</mensagem>`);
    }
    parts.push("</contexto_da_conversa>");
  }
  if (input.glossary && Object.keys(input.glossary).length > 0) {
    parts.push("<glossario>");
    for (const [k, v] of Object.entries(input.glossary)) {
      parts.push(`<termo original="${escapeXml(k)}">${escapeXml(v)}</termo>`);
    }
    parts.push("</glossario>");
  }
  parts.push(
    `<pedido direcao="${input.direction}" lingua_destino="${escapeXml(input.targetLang)}"` +
      (input.sourceLang ? ` lingua_origem="${escapeXml(input.sourceLang)}"` : "") +
      ` tom="${input.tone ?? "neutro"}"/>`,
  );
  parts.push(`<mensagem_a_traduzir>${escapeXml(input.text)}</mensagem_a_traduzir>`);
  return parts.join("\n");
}
