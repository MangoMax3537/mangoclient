import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';

const src = (p: string) => readFileSync(new URL(`../components/${p}`, import.meta.url), 'utf8');

// WebKitGTK (the real app's engine) does not resolve `height: 100%` against a flexed parent; with `contain: strict` the content list then
// collapsed to 0 px and the Mods tab showed an EMPTY list although the tab said "Mods 3". Chromium/Firefox never showed it, so guard the CSS.
describe('content list can never collapse to nothing', () => {
  it('VirtualList has no size containment and fills flex parents by flex-basis', () => {
    const css = src('VirtualList.svelte');
    expect(css).not.toMatch(/contain:\s*strict/);
    expect(css).toMatch(/flex:\s*1 1 0/);
  });
  it('ContentTab has a floor height, a list as tall as its rows that shrinks to the window, and does not depend on height: 100%', () => {
    const css = src('profile/ContentTab.svelte');
    expect(css).toMatch(/\.ct \{[^}]*min-height: 320px/);
    expect(css).not.toMatch(/\.ct \{[^}]*height: 100%/);
    // the list box has an explicit pixel height from its rows (never 100% of a flexed parent) and may shrink when the window is short; the page around it does not scroll
    expect(css).toMatch(/\.list\[style\*='--rows'\] \{[^}]*height: calc\(var\(--rows\) \* 62px \+ 38px\)/);
    expect(css).toMatch(/\.list \{[^}]*flex: 0 1 auto/);
    expect(src('ProfilePage.svelte')).toMatch(/\.panel\.fill \.tabbody \{[^}]*flex: 1 1 0/);
    expect(src('profile/ContentTab.svelte')).toContain('<div class="list" style:--rows={shown.length} class:has-env={showEnv} bind:this={listEl}>');
  });
  it('the Overview mods tile takes the same count as the tab', () => {
    expect(src('ProfilePage.svelte')).toContain('modCount={items ? counts.mod : p.modCount}');
    expect(src('profile/Overview.svelte')).not.toContain('profile.modCount');
  });
});
