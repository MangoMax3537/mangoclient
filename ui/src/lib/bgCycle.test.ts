import { describe, expect, it, vi } from 'vitest';
import { CYCLE_MS, CycleScheduler, Order, buildPool, poolKey, resolveAuto, shuffle } from './bgCycle';
import { buildWallpapers } from './wallpapers';

const walls = buildWallpapers(
  { wallpapers: [{ file: 'pale', label: 'Pale', versions: ['1.21.4'], scrim: 0.4 }, { file: 'badlands', label: 'B', generic: true }, { file: 'taiga', label: 'T', generic: true }] },
  { '/a/pale.webp': 'pale.url', '/a/badlands.jpg': 'bad.url', '/a/taiga.jpg': 'taiga.url' },
);

describe('pool', () => {
  it('every bundled wallpaper once, whatever its version rule or generic flag (no brand surface, no runtime panoramas)', () => {
    expect(buildPool(walls).map(poolKey)).toEqual(['w:pale', 'w:badlands', 'w:taiga']);
    expect(buildPool([...walls, walls[0]]).map(poolKey)).toEqual(['w:pale', 'w:badlands', 'w:taiga']);
  });
  it('an empty world has an empty pool (the logo is never a background slide)', () => { expect(buildPool([])).toEqual([]); });
});

describe('auto resolution on an instance hero', () => {
  const pool = buildPool(walls);
  it('ignores the Minecraft version: any version can get any wallpaper, a pick from the pool', () => {
    const picks = [0, 1, 2].map((salt) => resolveAuto({ profileId: 'p', pool, salt }));
    expect(new Set(picks.map(poolKey))).toEqual(new Set(['w:pale', 'w:badlands', 'w:taiga']));
  });
  it('is stable for the same instance and salt, differs between instances, and changes with the salt (= per app start)', () => {
    const a = resolveAuto({ profileId: 'abc', pool, salt: 7 });
    expect(poolKey(resolveAuto({ profileId: 'abc', pool, salt: 7 }))).toBe(poolKey(a));
    const picks = ['a', 'b', 'c', 'd', 'e', 'f', 'g', 'h'].map((id) => resolveAuto({ profileId: id, pool, salt: 0 }));
    expect(new Set(picks.map(poolKey)).size).toBeGreaterThan(1);
    for (const p of picks) expect(p.kind).toBe('wallpaper');
  });
  it('an empty pool still resolves (the instance hero falls back to its own surface)', () => {
    expect(resolveAuto({ profileId: 'p', pool: [] }).kind).toBe('brand');
  });
});

describe('Order (shuffle without repeats)', () => {
  const pool = buildPool(walls);
  it('visits every member before repeating and never shows the same one twice in a row, also across the wrap', () => {
    const o = new Order(); o.setPool(pool); o.seed('w:badlands');
    let prev = 'w:badlands';
    const seen: string[] = [];
    for (let i = 0; i < 60; i++) { const n = poolKey(o.next()!); expect(n).not.toBe(prev); prev = n; seen.push(n); }
    expect(new Set(seen).size).toBe(pool.length);
    // first round after the seed covers all but the seed
    expect(new Set(seen.slice(0, pool.length - 1)).size).toBe(pool.length - 1);
  });
  it('needs two members to cycle', () => {
    const o = new Order(); o.setPool(buildPool([]));
    expect(o.next()).toBeNull();
  });
  it('shuffle keeps all items', () => { expect(shuffle([1, 2, 3, 4, 5]).sort()).toEqual([1, 2, 3, 4, 5]); });
});

describe('delay', () => {
  it('is exactly 30 s', () => { expect(CYCLE_MS).toBe(30000); });
});

describe('CycleScheduler (fake timers)', () => {
  const make = (o: { fixedMs?: number } = {}) => {
    const next = vi.fn();
    const s = new CycleScheduler({ setTimeout: (f, ms) => setTimeout(f, ms), clearTimeout: (h) => clearTimeout(h as ReturnType<typeof setTimeout>), ...o }, next);
    return { s, next };
  };
  it('fires after the interval, then waits for done() before arming the next', () => {
    vi.useFakeTimers();
    const { s, next } = make();
    s.start(); s.setPaused(false);
    vi.advanceTimersByTime(CYCLE_MS - 1); expect(next).not.toHaveBeenCalled();
    vi.advanceTimersByTime(1); expect(next).toHaveBeenCalledTimes(1);
    vi.advanceTimersByTime(10 * CYCLE_MS); expect(next).toHaveBeenCalledTimes(1); // still decoding / fading
    s.done(); vi.advanceTimersByTime(CYCLE_MS); expect(next).toHaveBeenCalledTimes(2);
    vi.useRealTimers();
  });
  it('waits exactly 30 s per cycle, every time', () => {
    vi.useFakeTimers();
    const { s, next } = make();
    s.start(); s.setPaused(false);
    vi.advanceTimersByTime(29999); expect(next).not.toHaveBeenCalled();
    vi.advanceTimersByTime(1); expect(next).toHaveBeenCalledTimes(1);
    s.done(); vi.advanceTimersByTime(29999); expect(next).toHaveBeenCalledTimes(1);
    vi.advanceTimersByTime(1); expect(next).toHaveBeenCalledTimes(2);
    vi.useRealTimers();
  });
  it('pauses (hidden / blurred / Home not shown) and resumes with a fresh delay', () => {
    vi.useFakeTimers();
    const { s, next } = make();
    s.start(); s.setPaused(false);
    vi.advanceTimersByTime(20000);
    s.setPaused(true); expect(s.armed).toBe(false);
    vi.advanceTimersByTime(5 * CYCLE_MS); expect(next).not.toHaveBeenCalled();
    s.setPaused(false); expect(s.armed).toBe(true);
    vi.advanceTimersByTime(CYCLE_MS); expect(next).toHaveBeenCalledTimes(1);
    vi.useRealTimers();
  });
  it('does not run before start, and stop cancels', () => {
    vi.useFakeTimers();
    const { s, next } = make();
    s.setPaused(false); vi.advanceTimersByTime(CYCLE_MS * 2); expect(next).not.toHaveBeenCalled();
    s.start(); s.stop(); vi.advanceTimersByTime(CYCLE_MS * 2); expect(next).not.toHaveBeenCalled();
    vi.useRealTimers();
  });
  it('fixedMs (dev flag) overrides the interval', () => {
    vi.useFakeTimers();
    const { s, next } = make({ fixedMs: 3000 });
    s.start(); s.setPaused(false); vi.advanceTimersByTime(3000); expect(next).toHaveBeenCalledTimes(1);
    vi.useRealTimers();
  });
});

import { resolveBackground, choiceFromBackground } from './instanceIcon';
import { MANGO_CLIENT_ID } from './wallpapers';
describe('built-in MangoClient wallpaper', () => {
  const ctx = { mcVersion: '1.21.4', profileId: 'p', panorama: null, wallpapers: [] as never[] };
  it('fits the backend wallpaper-id rule ([a-z0-9-], 1..64)', () => { expect(MANGO_CLIENT_ID).toMatch(/^[a-z0-9-]{1,64}$/); });
  it('wallpaper:mango-client resolves to the brand surface even without any image file', () => {
    expect(resolveBackground({ kind: 'wallpaper', id: MANGO_CLIENT_ID }, ctx)).toEqual({ kind: 'watermark' });
  });
  it('the picker keeps it as a wallpaper choice (not "auto")', () => {
    expect(choiceFromBackground({ kind: 'wallpaper', id: MANGO_CLIENT_ID }, [])).toMatchObject({ kind: 'wallpaper', id: 'mango-client' });
  });
  it('it is not a member of the auto / Home pool', () => { expect(buildPool([]).map(poolKey)).not.toContain('brand'); });
});

describe('CycleScheduler restart', () => {
  it('re-arms after stop() mid-swap (a stale waiting flag must not block it) and when started late', () => {
    vi.useFakeTimers();
    const next = vi.fn();
    const s = new CycleScheduler({ setTimeout: (f, ms) => setTimeout(f, ms), clearTimeout: (h) => clearTimeout(h as ReturnType<typeof setTimeout>) }, next);
    s.setPaused(false);
    vi.advanceTimersByTime(CYCLE_MS * 3); expect(next).not.toHaveBeenCalled(); // not started yet (no profile)
    s.start(); vi.advanceTimersByTime(CYCLE_MS); expect(next).toHaveBeenCalledTimes(1); // now waiting for done()
    s.stop(); s.start(); vi.advanceTimersByTime(CYCLE_MS); expect(next).toHaveBeenCalledTimes(2);
    vi.useRealTimers();
  });
});
