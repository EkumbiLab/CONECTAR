// Limite diário do plano grátis e cache de frases curtas.
// Fase 0: tudo em memória. MVP: mover para Firestore/Redis para sobreviver a reinícios.

export type Plan = "gratis" | "pro" | "negocios";

export class DailyQuota {
  private counts = new Map<string, number>();
  private day = DailyQuota.today();

  constructor(private readonly freeLimit: number) {}

  static today(now = new Date()): string {
    return now.toISOString().slice(0, 10);
  }

  private rollover(now: Date) {
    const d = DailyQuota.today(now);
    if (d !== this.day) {
      this.day = d;
      this.counts.clear();
    }
  }

  /** Devolve quantas traduções restam hoje (Infinity para planos pagos). */
  remaining(installId: string, plan: Plan, now = new Date()): number {
    if (plan !== "gratis") return Infinity;
    this.rollover(now);
    return Math.max(0, this.freeLimit - (this.counts.get(installId) ?? 0));
  }

  consume(installId: string, plan: Plan, now = new Date()): void {
    if (plan !== "gratis") return;
    this.rollover(now);
    this.counts.set(installId, (this.counts.get(installId) ?? 0) + 1);
  }
}

/** Cache LRU simples: Map mantém a ordem de inserção. */
export class LruCache<V> {
  private map = new Map<string, V>();
  constructor(private readonly max: number) {}

  get(key: string): V | undefined {
    const v = this.map.get(key);
    if (v !== undefined) {
      this.map.delete(key);
      this.map.set(key, v);
    }
    return v;
  }

  set(key: string, value: V): void {
    this.map.delete(key);
    this.map.set(key, value);
    if (this.map.size > this.max) {
      const oldest = this.map.keys().next().value;
      if (oldest !== undefined) this.map.delete(oldest);
    }
  }

  get size(): number {
    return this.map.size;
  }
}
