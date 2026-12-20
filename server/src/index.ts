import { serve } from "@hono/node-server";
import Anthropic from "@anthropic-ai/sdk";
import { loadConfig } from "./config.js";
import { createApp } from "./app.js";
import type { LlmClient } from "./translate.js";

const config = loadConfig();
const client = new Anthropic({ apiKey: config.anthropicApiKey, maxRetries: 1, timeout: 10_000 });
const app = createApp(config, client as unknown as LlmClient);

serve({ fetch: app.fetch, port: config.port }, (info) => {
  console.log(`Conectar servidor a correr na porta ${info.port} com o modelo ${config.model}`);
});
