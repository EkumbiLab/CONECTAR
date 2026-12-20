import { SYSTEM_PROMPT, buildUserPrompt, type TranslateInput } from "./prompt.js";

export interface TranslateResult {
  translation: string;
  backTranslation: string;
  detectedLang: string;
  notes: string[];
}

// Interface mínima do cliente da Anthropic, para os testes poderem simular a IA.
export interface LlmClient {
  messages: {
    create(params: {
      model: string;
      max_tokens: number;
      system: string;
      messages: { role: "user"; content: string }[];
    }): Promise<{ content: { type: string; text?: string }[] }>;
  };
}

export class TranslationError extends Error {}

export function parseModelJson(raw: string): TranslateResult {
  const start = raw.indexOf("{");
  const end = raw.lastIndexOf("}");
  if (start === -1 || end <= start) throw new TranslationError("Resposta da IA sem JSON");
  let obj: unknown;
  try {
    obj = JSON.parse(raw.slice(start, end + 1));
  } catch {
    throw new TranslationError("JSON da IA inválido");
  }
  const o = obj as Record<string, unknown>;
  if (typeof o.translation !== "string" || o.translation.length === 0) {
    throw new TranslationError("JSON da IA sem tradução");
  }
  return {
    translation: o.translation,
    backTranslation: typeof o.backTranslation === "string" ? o.backTranslation : "",
    detectedLang: typeof o.detectedLang === "string" ? o.detectedLang : "",
    notes: Array.isArray(o.notes) ? o.notes.filter((n): n is string => typeof n === "string") : [],
  };
}

export async function translate(
  client: LlmClient,
  model: string,
  input: TranslateInput,
): Promise<TranslateResult> {
  // Tradução + retrotradução + notas: ~3x o tamanho do texto, com folga.
  const maxTokens = Math.min(4096, 256 + Math.ceil(input.text.length * 1.5));
  const userPrompt = buildUserPrompt(input);

  let lastError: unknown;
  for (let attempt = 0; attempt < 2; attempt++) {
    try {
      const res = await client.messages.create({
        model,
        max_tokens: maxTokens,
        system: SYSTEM_PROMPT,
        messages: [{ role: "user", content: userPrompt }],
      });
      const text = res.content
        .filter((b) => b.type === "text" && typeof b.text === "string")
        .map((b) => b.text)
        .join("");
      return parseModelJson(text);
    } catch (err) {
      lastError = err;
      // Só repete uma vez, e só se o JSON veio mal formado.
      if (!(err instanceof TranslationError)) break;
    }
  }
  throw lastError;
}
