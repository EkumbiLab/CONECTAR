import { test } from "node:test";
import assert from "node:assert/strict";
import { createApp } from "../src/app.js";
import { parseModelJson } from "../src/translate.js";
import { buildUserPrompt } from "../src/prompt.js";
import type { Config } from "../src/config.js";
import type { LlmClient } from "../src/translate.js";

const config: Config = {
  anthropicApiKey: "x",
  appKey: "segredo-de-teste",
  model: "claude-haiku-5-5",
  port: 0,
  freeDailyLimit: 2,
  cacheMaxEntries: 10,
  cacheMaxChars: 40,
};

function fakeClient(reply: string | (() => string), calls: { n: number; last?: string }) {
  const client: LlmClient = {
    messages: {
      async create(params) {
        calls.n++;
        calls.last = params.messages[0].content;
        const text = typeof reply === "function" ? reply() : reply;
        return { content: [{ type: "text", text }] };
      },
    },
  };
  return client;
}

const okReply = JSON.stringify({
  translation: "Good morning, my friend!",
  backTranslation: "Bom dia, meu amigo!",
  detectedLang: "pt",
  notes: [],
});

function post(app: ReturnType<typeof createApp>, body: object, key = config.appKey) {
  return app.request("/v1/translate", {
    method: "POST",
    headers: { "content-type": "application/json", "x-conectar-app-key": key },
    body: JSON.stringify(body),
  });
}

const base = { installId: "instalacao-123", text: "Bom dia, mano!", targetLang: "en", direction: "enviada" };

test("traduz e devolve retrotradução", async () => {
  const calls = { n: 0 };
  const app = createApp(config, fakeClient(okReply, calls));
  const res = await post(app, base);
  assert.equal(res.status, 200);
  const json = await res.json();
  assert.equal(json.translation, "Good morning, my friend!");
  assert.equal(json.backTranslation, "Bom dia, meu amigo!");
  assert.equal(json.cached, false);
  assert.equal(calls.n, 1);
});

test("recusa sem a chave do app", async () => {
  const app = createApp(config, fakeClient(okReply, { n: 0 }));
  const res = await post(app, base, "errada");
  assert.equal(res.status, 401);
});

test("frases curtas repetidas vêm da cache e não gastam IA", async () => {
  const calls = { n: 0 };
  const app = createApp(config, fakeClient(okReply, calls));
  await post(app, base);
  const res = await post(app, { ...base, installId: "outro-utilizador-456" });
  const json = await res.json();
  assert.equal(json.cached, true);
  assert.equal(calls.n, 1);
});

test("plano grátis para no limite diário; Pro não", async () => {
  const calls = { n: 0 };
  const app = createApp(config, fakeClient(okReply, calls));
  const longText = "Esta mensagem é longa o suficiente para não entrar na cache, número ";
  assert.equal((await post(app, { ...base, text: longText + 1 })).status, 200);
  assert.equal((await post(app, { ...base, text: longText + 2 })).status, 200);
  assert.equal((await post(app, { ...base, text: longText + 3 })).status, 429);
  assert.equal((await post(app, { ...base, text: longText + 4, plan: "pro" })).status, 200);
});

test("se a IA falhar, pede ao app para usar a tradução offline", async () => {
  const app = createApp(config, fakeClient("isto não é json", { n: 0 }));
  const res = await post(app, { ...base, text: "Uma mensagem qualquer que não vai para a cache" });
  assert.equal(res.status, 502);
  const json = await res.json();
  assert.equal(json.usarOffline, true);
});

test("JSON com texto à volta é aceite", () => {
  const r = parseModelJson("Aqui está:\n" + okReply + "\n");
  assert.equal(r.translation, "Good morning, my friend!");
});

test("contexto e glossário entram no prompt, com escape de XML", () => {
  const p = buildUserPrompt({
    text: "Envia <já> o preço",
    targetLang: "fr",
    direction: "enviada",
    context: [{ from: "contacto", text: "Quel est le prix ?" }],
    glossary: { "cimento": "ciment" },
  });
  assert.match(p, /<contexto_da_conversa>/);
  assert.match(p, /Quel est le prix/);
  assert.match(p, /termo original="cimento">ciment/);
  assert.match(p, /&lt;já&gt;/);
});
