// Corre o conjunto de frases de teste contra o servidor e mede o tempo de cada tradução.
// Uso: CONECTAR_URL=http://localhost:8080 CONECTAR_APP_KEY=... npm run frases

import { readFileSync } from "node:fs";

const url = process.env.CONECTAR_URL ?? "http://localhost:8080";
const key = process.env.CONECTAR_APP_KEY ?? "";
const frases = JSON.parse(readFileSync(new URL("./frases.json", import.meta.url), "utf8")) as Record<string, unknown>[];

const tempos: number[] = [];
for (const f of frases) {
  const t0 = Date.now();
  const res = await fetch(`${url}/v1/translate`, {
    method: "POST",
    headers: { "content-type": "application/json", "x-conectar-app-key": key },
    body: JSON.stringify({ installId: "teste-frases-local", plan: "pro", ...f }),
  });
  const ms = Date.now() - t0;
  const json = (await res.json()) as Record<string, unknown>;
  tempos.push(ms);
  console.log(`\n[${res.status}] ${ms} ms  →  ${f.targetLang}`);
  console.log(`  original:  ${f.text}`);
  console.log(`  tradução:  ${json.translation ?? json.error}`);
  if (json.backTranslation) console.log(`  retro:     ${json.backTranslation}`);
  if (Array.isArray(json.notes) && json.notes.length) console.log(`  notas:     ${json.notes.join(" | ")}`);
}

tempos.sort((a, b) => a - b);
const media = Math.round(tempos.reduce((s, x) => s + x, 0) / tempos.length);
const p90 = tempos[Math.floor(tempos.length * 0.9) - 1] ?? tempos.at(-1);
console.log(`\nMédia: ${media} ms · P90: ${p90} ms · Meta: < 1500 ms → ${media < 1500 ? "OK" : "ACIMA DA META"}`);
