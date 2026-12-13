import { buildPool } from './bgCycle';
import { describe, expect, it } from 'vitest';
import {
  BRAND_ICON_ID, PANORAMA_BLUR, choiceFromIcon, sameChoice, backgroundStyle, blockErrorKey, blockForSeed, choiceFromBackground, panoramaAngle, panoramaDelay, pickerState, previewBackground, resolveBackground,
  resolveInstanceIcon, sameBackground, type BackgroundContext,
} from './instanceIcon';
import { buildWallpapers } from './wallpapers';
import type { BlockIcon, BlockIconsStatus, PanoramaSet } from './types';

const face = 'x.png';
const blk = (id: string): BlockIcon => ({ id, label: id, faces: { top: face, left: face, right: face } });
const ready: BlockIconsStatus = { state: 'ready', mcVersion: '1.21.4', blocks: [blk('dirt'), blk('tnt'), blk('oak_log')] };
const missing: BlockIconsStatus = { state: 'missing', mcVersion: null, blocks: [] };

describe('the MangoClient icon as an explicit choice', () => {
  it('resolves to the brand icon even with a ready gallery and an auto block', () => {
    const r = resolveInstanceIcon({ coverUrl: null, icon: { kind: 'block', block: BRAND_ICON_ID }, autoBlock: 'dirt' }, ready);
    expect(r).toEqual({ kind: 'brand' });
    expect(BRAND_ICON_ID).toBe('mangoclient');
  });
  it('round-trips through the picker choice and sameChoice', () => {
    const c = choiceFromIcon({ kind: 'block', block: BRAND_ICON_ID });
    expect(c).toEqual({ kind: 'block', block: 'mangoclient' });
    expect(sameChoice(c, { kind: 'block', block: 'mangoclient' })).toBe(true);
    expect(sameChoice(c, { kind: 'auto' })).toBe(false);
  });
});

describe('icon resolution order', () => {
  it('image icon wins over everything', () => {
    const r = resolveInstanceIcon({ coverUrl: 'c.png', icon: { kind: 'image' }, autoBlock: 'dirt' }, ready);
    expect(r).toEqual({ kind: 'image', src: 'c.png' });
  });
  it('a chosen block beats the auto block', () => {
    const r = resolveInstanceIcon({ coverUrl: null, icon: { kind: 'block', block: 'tnt' }, autoBlock: 'dirt' }, ready);
    expect(r.kind === 'block' && r.block.id).toBe('tnt');
    expect(r.kind === 'block' && r.auto).toBe(false);
  });
  it('a block choice with a leftover cover still shows the block', () => {
    const r = resolveInstanceIcon({ coverUrl: 'old.png', icon: { kind: 'block', block: 'tnt' }, autoBlock: null }, ready);
    expect(r.kind).toBe('block');
  });
  it('falls back to autoBlock when the gallery is ready', () => {
    const r = resolveInstanceIcon({ coverUrl: null, icon: null, autoBlock: 'oak_log' }, ready);
    expect(r.kind === 'block' && r.block.id).toBe('oak_log');
    expect(r.kind === 'block' && r.auto).toBe(true);
  });
  it('shows the MangoClient icon while the gallery is not ready, or for unknown blocks, or without a profile', () => {
    expect(resolveInstanceIcon({ coverUrl: null, icon: null, autoBlock: 'dirt' }, missing)).toEqual({ kind: 'brand' });
    expect(resolveInstanceIcon({ coverUrl: null, icon: { kind: 'block', block: 'nope' }, autoBlock: null }, ready)).toEqual({ kind: 'brand' });
    expect(resolveInstanceIcon({ coverUrl: null, icon: { kind: 'block', block: 'tnt' }, autoBlock: null }, null)).toEqual({ kind: 'brand' });
    expect(resolveInstanceIcon(null, ready)).toEqual({ kind: 'brand' });
  });
  it('image icon without a cover falls through', () => {
    expect(resolveInstanceIcon({ coverUrl: null, icon: { kind: 'image' }, autoBlock: 'dirt' }, ready).kind).toBe('block');
  });
  it('blockForSeed is deterministic and empty-safe', () => {
    expect(blockForSeed('a', ready.blocks)?.id).toBe(blockForSeed('a', ready.blocks)?.id);
    expect(blockForSeed('a', [])).toBeNull();
  });
});

describe('picker state mapping', () => {
  it('maps every backend state', () => {
    expect(pickerState(null).state).toBe('missing');
    expect(pickerState(missing).state).toBe('missing');
    expect(pickerState({ state: 'preparing', mcVersion: null, blocks: [] }).state).toBe('preparing');
    expect(pickerState(ready)).toEqual({ state: 'ready', blocks: ready.blocks });
    expect(pickerState({ state: 'error', mcVersion: null, blocks: [], errorCode: 'blocks.jar_unreadable' })).toEqual({ state: 'error', key: 'blocks.err.jar_unreadable' });
  });
  it('maps error codes to message keys', () => {
    expect(blockErrorKey('blocks.incomplete')).toBe('blocks.err.incomplete');
    expect(blockErrorKey('blocks.bad_manifest')).toBe('blocks.err.bad_manifest');
    expect(blockErrorKey('net.request')).toBe('blocks.err.net');
    expect(blockErrorKey(undefined)).toBe('blocks.err.generic');
    expect(blockErrorKey('weird')).toBe('blocks.err.generic');
  });
});

const set: PanoramaSet = { mcVersion: '1.21.4', source: 'own', faces: ['a', 'b', 'c', 'd', 'e', 'f'] };
const walls = buildWallpapers(
  { wallpapers: [{ file: 'pale-garden', label: 'Pale', versions: ['1.21.4'], scrim: 0.4 }, { file: 'badlands', label: 'B', generic: true }] },
  { '/a/pale-garden.webp': 'pale.url', '/a/badlands.jpg': 'bad.url' },
);
const ctx = (o: Partial<BackgroundContext> = {}): BackgroundContext => ({ mcVersion: '1.21.4', profileId: 'p1', panorama: set, wallpapers: walls, ...o });

describe('background resolution', () => {
  const urls = ['pale.url', 'bad.url'];
  it('image', () => {
    expect(resolveBackground({ kind: 'image', url: 'u' }, ctx())).toMatchObject({ kind: 'image', url: 'u', source: 'custom', scrim: 0.6 });
  });
  it('auto = a bundled wallpaper for any Minecraft version (no version rule), with its own scrim; nothing bundled gives the watermark', () => {
    for (const v of ['1.21.4', '1.7.10', '26.3']) {
      const r = resolveBackground({ kind: 'auto' }, ctx({ mcVersion: v }));
      expect(r).toMatchObject({ kind: 'image', source: 'wallpaper' });
      expect(urls).toContain((r as { url: string }).url);
    }
    expect(resolveBackground({ kind: 'auto' }, ctx({ wallpapers: [], panorama: null }))).toEqual({ kind: 'watermark' });
    expect(resolveBackground(undefined, ctx()).kind).toBe('image');
  });
  it('the retired panorama / none kinds of older versions resolve like auto', () => {
    expect(resolveBackground({ kind: 'panorama' }, ctx()).kind).toBe('image');
    expect(resolveBackground({ kind: 'none' }, ctx()).kind).toBe('image');
  });
  it('a wallpaper kind resolves by id with the wallpaper scrim; an unknown id falls back to auto', () => {
    expect(resolveBackground({ kind: 'wallpaper', id: 'badlands' }, ctx())).toMatchObject({ kind: 'image', url: 'bad.url', source: 'wallpaper' });
    expect(urls).toContain((resolveBackground({ kind: 'wallpaper', id: 'gone' }, ctx()) as { url: string }).url);
  });
  it('dim and blur: the instance override wins, else the resolved default', () => {
    const img = resolveBackground({ kind: 'wallpaper', id: 'pale-garden' }, ctx());
    expect(backgroundStyle({ kind: 'auto' }, img)).toEqual({ dim: 0.4, blur: 0 });
    expect(backgroundStyle({ kind: 'auto', dim: 0.8, blur: 12 }, img)).toEqual({ dim: 0.8, blur: 12 });
    expect(backgroundStyle({ kind: 'auto', dim: 0 }, img).dim).toBe(0);
    expect(backgroundStyle({ kind: 'auto' }, { kind: 'plain' })).toEqual({ dim: 0.6, blur: 0 });
  });
  it('picker drafts', () => {
    expect(choiceFromBackground({ kind: 'panorama' })).toEqual({ kind: 'auto' });
    expect(choiceFromBackground({ kind: 'none' })).toEqual({ kind: 'auto' });
    expect(choiceFromBackground({ kind: 'auto' })).toEqual({ kind: 'auto' });
    expect(choiceFromBackground({ kind: 'image', url: 'u' })).toEqual({ kind: 'keep' });
    expect(choiceFromBackground({ kind: 'wallpaper', id: 'badlands' }, walls)).toEqual({ kind: 'wallpaper', id: 'badlands', label: 'B', url: 'bad.url' });
    expect(choiceFromBackground({ kind: 'wallpaper', id: 'gone' }, walls)).toEqual({ kind: 'auto' });
    expect(sameBackground({ kind: 'image', path: 'a', name: 'a', preview: null }, { kind: 'image', path: 'b', name: 'b', preview: null })).toBe(false);
    expect(previewBackground({ kind: 'wallpaper', id: 'badlands', label: 'B', url: 'x' }, { kind: 'auto' })).toEqual({ kind: 'wallpaper', id: 'badlands' });
    expect(previewBackground({ kind: 'keep' }, { kind: 'auto' })).toEqual({ kind: 'auto' });
  });
});

describe('panorama angle', () => {
  it('is deterministic per id, in range, and differs between instances', () => {
    const a = panoramaAngle('3f1c2a7e-5b1d-4c0a-9d51-0a6f5e2b7c11');
    expect(a).toBe(panoramaAngle('3f1c2a7e-5b1d-4c0a-9d51-0a6f5e2b7c11'));
    const seen = new Set<number>();
    for (let i = 0; i < 50; i++) { const x = panoramaAngle(`id-${i}`); expect(x).toBeGreaterThanOrEqual(0); expect(x).toBeLessThan(360); seen.add(x); }
    expect(seen.size).toBeGreaterThan(30);
  });
  it('start delay is negative and within one revolution', () => {
    expect(panoramaDelay(0)).toBe(-0);
    expect(panoramaDelay(180)).toBe(-60);
  });
});
