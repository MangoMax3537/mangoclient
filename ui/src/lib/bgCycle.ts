// Background pool + cycling (UI rules for "auto" backgrounds).
//   Pool = every wallpaper bundled with the app (assets/backgrounds). Every Minecraft version / instance may show any of them: there is no
//   version rule. Minecraft panoramas are not part of it. Auto starts on a random member on every app start and then crossfades to the next
//   shuffled one every 30 s (exactly, no jitter).
import { hashId } from './fallbackImage';
import type { Wallpaper } from './wallpapers';
import type { PanoramaSet } from './types';

export type PoolItem =
  | { kind: 'wallpaper'; id: string; url: string; scrim: number }
  | { kind: 'panorama'; id: string; set: PanoramaSet }
  | { kind: 'brand'; id: 'brand' };

export const poolKey = (i: PoolItem): string => (i.kind === 'wallpaper' ? `w:${i.id}` : i.kind === 'panorama' ? `p:${i.id}` : 'brand');

/** Every bundled wallpaper once, in a stable order. Only bundled images: the MangoClient logo and runtime panoramas are never background slides. */
export function buildPool(wallpapers: readonly Wallpaper[]): PoolItem[] {
  const seen = new Set<string>();
  const pool: PoolItem[] = [];
  for (const w of wallpapers) if (!seen.has(w.id)) { seen.add(w.id); pool.push({ kind: 'wallpaper', id: w.id, url: w.url, scrim: w.scrim }); }
  return pool;
}

/** Chosen once per app start: which member of the pool an instance's own `auto` hero shows differs from run to run. */
const SESSION_SALT = Math.floor(Math.random() * 0x7fffffff);

export interface AutoCtx { profileId: string; pool: readonly PoolItem[]; salt?: number }
/** The instance's own hero for kind 'auto': a pick from the pool that differs per instance and per app start. */
export function resolveAuto(c: AutoCtx): PoolItem {
  // only reachable with no image at all: the instance hero falls back to its own MangoClient surface (never part of the cycling pool)
  const pool: readonly PoolItem[] = c.pool.length ? c.pool : [{ kind: 'brand', id: 'brand' }];
  return pool[(hashId(c.profileId) + (c.salt ?? SESSION_SALT)) % pool.length];
}

/* ---- the cycle ---- */
/** Time between two background changes. */
export const CYCLE_MS = 30_000;
export const FADE_MS = 1800;

/** Fisher-Yates over a copy. */
export function shuffle<T>(a: readonly T[], rand: () => number = Math.random): T[] {
  const o = [...a];
  for (let i = o.length - 1; i > 0; i--) { const j = Math.floor(rand() * (i + 1)); [o[i], o[j]] = [o[j], o[i]]; }
  return o;
}

/** Shuffled order that never repeats an item back to back, also across the wrap (the new first is never the previous last). */
export class Order {
  #items: PoolItem[] = [];
  #queue: PoolItem[] = [];
  #last: string | null = null;
  constructor(private rand: () => number = Math.random) {}
  setPool(pool: readonly PoolItem[]): void {
    const keys = pool.map(poolKey).join('|');
    if (keys === this.#items.map(poolKey).join('|')) return;
    this.#items = [...pool];
    this.#queue = this.#queue.filter((q) => this.#items.some((i) => poolKey(i) === poolKey(q)));
  }
  get size(): number { return this.#items.length; }
  /** Marks what is on screen now so it is not picked next. */
  seed(key: string | null): void { this.#last = key; this.#queue = this.#queue.filter((q) => poolKey(q) !== key); }
  next(): PoolItem | null {
    if (this.#items.length < 2) return null;
    if (!this.#queue.length) {
      let q = shuffle(this.#items, this.rand);
      if (q.length > 1 && poolKey(q[0]) === this.#last) { const j = 1 + Math.floor(this.rand() * (q.length - 1)); [q[0], q[j]] = [q[j], q[0]]; }
      this.#queue = q;
    }
    const n = this.#queue.shift() as PoolItem;
    this.#last = poolKey(n);
    return n;
  }
}

export interface SchedulerDeps {
  setTimeout: (fn: () => void, ms: number) => unknown;
  clearTimeout: (h: unknown) => void;
  /** Overrides the delay (dev flag `?mockCycleMs=`). */
  fixedMs?: number | null;
}

/**
 * The timer behind Home cycling. `onNext` is called when it is time to move on; the caller loads + decodes the next image and then calls
 * `done()` which arms the next cycle. Paused (timer cleared, a full fresh interval on resume) while hidden / blurred.
 */
export class CycleScheduler {
  #h: unknown = null;
  #running = false;
  #paused = true;
  #waiting = false;
  constructor(private deps: SchedulerDeps, private onNext: () => void) {}
  get armed(): boolean { return this.#h !== null; }
  get running(): boolean { return this.#running; }
  start(): void { this.#running = true; this.#waiting = false; this.#arm(); }
  stop(): void { this.#running = false; this.#clear(); }
  /** `paused` = hidden document, blurred window or Home not shown. */
  setPaused(p: boolean): void { this.#paused = p; if (p) this.#clear(); else this.#arm(); }
  /** The swap finished (or failed): arm the next cycle. */
  done(): void { this.#waiting = false; this.#arm(); }
  #clear(): void { if (this.#h !== null) { this.deps.clearTimeout(this.#h); this.#h = null; } }
  #arm(): void {
    if (!this.#running || this.#paused || this.#waiting || this.#h !== null) return;
    const ms = this.deps.fixedMs && this.deps.fixedMs > 0 ? this.deps.fixedMs : CYCLE_MS;
    this.#h = this.deps.setTimeout(() => { this.#h = null; this.#waiting = true; this.onNext(); }, ms);
  }
}
