import { Hono } from "hono";
import { z } from "zod";
import { createHash, timingSafeEqual } from "node:crypto";
import { translate, TranslationError, type LlmClient, type TranslateResult } from "./translate.js";
import { DailyQuota, LruCache } from "./limits.js";
import type { Config } from "./config.js";

const RequestSchema = z.object({
  installId: z.string().min(8).max(128),
  plan: z.enum(["gratis", "pro", "negocios"]).default("gratis"),
  text: z.string().min(1).max(4000),
  targetLang: z.string().min(2).max(20),
  sourceLang: z.string().min(2).max(20).optional(),
  tone: z.enum(["neutro", "formal", "casual", "carinhoso", "comercial"]).optional(),
  direction: z.enum(["recebida", "enviada"]),
  context: z
    .array(z.object({ from: z.enum(["eu", "contacto"]), text: z.string().max(2000) }))
    .max(20)
    .optional(),
  glossary: z.record(z.string().max(100), z.string().max(100)).optional(),
});

function safeEqual(a: string, b: string): boolean {
  const ba = Buffer.from(a);
  const bb = Buffer.from(b);
  return ba.length === bb.length && timingSafeEqual(ba, bb);
}

export function createApp(config: Config, client: LlmClient) {
  const app = new Hono();
  const quota = new DailyQuota(config.freeDailyLimit);
  const cache = new LruCache<TranslateResult>(config.cacheMaxEntries);

  app.get("/health", (c) => c.json({ ok: true, model: config.model, cache: cache.size }));

  app.post("/v1/translate", async (c) => {
    const started = Date.now();

    // TODO(MVP): substituir pelo token do Play Integrity e verificar o plano pela Play Developer API.
    const key = c.req.header("x-conectar-app-key") ?? "";
    if (!safeEqual(key, config.appKey)) return c.json({ error: "nao_autorizado" }, 401);

    let body: unknown;
    try {
      body = await c.req.json();
    } catch {
      return c.json({ error: "json_invalido" }, 400);
    }
    const parsed = RequestSchema.safeParse(body);
    if (!parsed.success) {
      return c.json({ error: "pedido_invalido", detalhes: parsed.error.issues }, 400);
    }
    const req = parsed.data;

    // Frases curtas sem glossário vão à cache ("ok", "bom dia", "obrigado").
    const cacheable = req.text.length <= config.cacheMaxChars && !req.glossary;
    const cacheKey = cacheable
      ? createHash("sha256")
          .update([req.text.trim().toLowerCase(), req.targetLang, req.tone ?? "neutro", req.direction].join("\u0000"))
          .digest("hex")
      : "";
    if (cacheable) {
      const hit = cache.get(cacheKey);
      if (hit) {
        return c.json({ ...hit, cached: true, remaining: quota.remaining(req.installId, req.plan), ms: Date.now() - started });
      }
    }

    if (quota.remaining(req.installId, req.plan) <= 0) {
      return c.json({ error: "limite_diario", limite: config.freeDailyLimit }, 429);
    }

    try {
      const result = await translate(client, config.model, req);
      quota.consume(req.installId, req.plan);
      if (cacheable) cache.set(cacheKey, result);
      const ms = Date.now() - started;
      console.log(JSON.stringify({ evt: "traducao", ms, chars: req.text.length, alvo: req.targetLang }));
      return c.json({ ...result, cached: false, remaining: quota.remaining(req.installId, req.plan), ms });
    } catch (err) {
      console.error(JSON.stringify({ evt: "erro", msg: String(err) }));
      // O app passa sozinho para a tradução offline (ML Kit) quando recebe 502/503.
      const status = err instanceof TranslationError ? 502 : 503;
      return c.json({ error: "traducao_indisponivel", usarOffline: true }, status);
    }
  });

  return app;
}
