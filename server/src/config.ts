// Configuração lida das variáveis de ambiente.
// A chave da Anthropic vive SÓ aqui no servidor, nunca dentro do app.

export interface Config {
  anthropicApiKey: string;
  appKey: string; // segredo partilhado com o app (fase 0); trocar por Play Integrity no MVP
  model: string;
  port: number;
  freeDailyLimit: number;
  cacheMaxEntries: number;
  cacheMaxChars: number;
}

export function loadConfig(env: NodeJS.ProcessEnv = process.env): Config {
  const anthropicApiKey = env.ANTHROPIC_API_KEY ?? "";
  const appKey = env.CONECTAR_APP_KEY ?? "";
  if (!anthropicApiKey) throw new Error("Falta ANTHROPIC_API_KEY");
  if (!appKey) throw new Error("Falta CONECTAR_APP_KEY");
  return {
    anthropicApiKey,
    appKey,
    model: env.CONECTAR_MODEL ?? "claude-haiku-5-5",
    port: Number(env.PORT ?? 8080),
    freeDailyLimit: Number(env.FREE_DAILY_LIMIT ?? 20),
    cacheMaxEntries: Number(env.CACHE_MAX_ENTRIES ?? 5000),
    cacheMaxChars: Number(env.CACHE_MAX_CHARS ?? 40),
  };
}
