<script lang="ts">
  // The first-run tour: right after the setup, an arrow points at each part of the rail in turn with one sentence about it. It starts with the
  // "+" (that is where the first instance comes from). Esc or "Skip" ends it; it runs once.
  import { onMount, tick } from 'svelte';
  import ArrowLeftIcon from 'phosphor-svelte/lib/ArrowLeftIcon';
  import type { Key } from '../lib/i18n';
  import { nav, t, ui } from '../lib/stores.svelte';

  const STEPS: { target: string; key: string }[] = [
    { target: 'add', key: 'add' },
    { target: 'home', key: 'home' },
    { target: 'library', key: 'library' },
    { target: 'discover', key: 'discover' },
    { target: 'servers', key: 'servers' },
    { target: 'skins', key: 'skins' },
    { target: 'account', key: 'account' },
    { target: 'settings', key: 'settings' },
  ];
  let i = $state(0);
  let rect = $state<{ left: number; top: number; width: number; height: number } | null>(null);
  let bubble: HTMLDivElement | undefined = $state();
  const step = $derived(STEPS[i]);
  const last = $derived(i === STEPS.length - 1);

  function measure() {
    const el = document.querySelector<HTMLElement>(`[data-tour="${step.target}"]`);
    const r = el?.getBoundingClientRect();
    // the tour starts below the title bar (the window stays draggable and closable); positions are relative to it
    off = document.querySelector('header.strip')?.getBoundingClientRect().bottom ?? 0;
    rect = r && r.width ? { left: r.left, top: r.top - off, width: r.width, height: r.height } : null;
    vh = (document.documentElement.clientHeight || window.innerHeight) - off;
    if (bubble) bh = bubble.offsetHeight;
  }
  $effect(() => { void i; void tick().then(measure); });
  onMount(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') { e.preventDefault(); done(); }
      else if (e.key === 'ArrowRight' || e.key === 'Enter') { e.preventDefault(); next(); }
      else if (e.key === 'ArrowLeft' && i > 0) { e.preventDefault(); i -= 1; }
    };
    window.addEventListener('keydown', onKey, true);
    window.addEventListener('resize', measure);
    void tick().then(() => bubble?.querySelector<HTMLElement>('.btn.accent')?.focus());
    return () => { window.removeEventListener('keydown', onKey, true); window.removeEventListener('resize', measure); };
  });
  function next() { if (last) done(); else i += 1; }
  function done() {
    ui.tour = false;
    // the last word is the first instance: open the dialog right away
    if (last) nav.newProfile = true;
  }
  const PAD = 6;
  // the bubble sits beside the target, centred on it but kept inside the window (by its real height); the arrow always points at the
  // target's middle and stays inside the bubble's edge
  let bh = $state(180);
  let vh = $state(window.innerHeight);
  let off = $state(0);
  // measured, not bound: WebKitGTK reported the bound height late, which pushed the bubble's bottom out of the window
  $effect(() => {
    if (!bubble) return;
    const ro = new ResizeObserver(() => { if (bubble) bh = bubble.offsetHeight; });
    ro.observe(bubble);
    return () => ro.disconnect();
  });
  const bubbleTop = $derived(rect ? Math.max(16, Math.min(vh - bh - 16, rect.top + rect.height / 2 - bh / 2)) : 0);
  const arrowTop = $derived(rect ? Math.max(8, Math.min(bh - 32, rect.top + rect.height / 2 - bubbleTop - 12)) : 0);
</script>

{#if rect}
  <div class="tour" style:top="{off}px" role="dialog" aria-modal="true" aria-labelledby="tour-t">
    <!-- the spotlight: everything else is dimmed by the ring's huge shadow -->
    <div class="spot" style:left="{rect.left - PAD}px" style:top="{rect.top - PAD}px" style:width="{rect.width + PAD * 2}px" style:height="{rect.height + PAD * 2}px"></div>
    <div bind:this={bubble} class="bubble" style:left="{rect.left + rect.width + PAD + 44}px" style:top="{bubbleTop}px">
      <span class="arrow" aria-hidden="true" style:top="{arrowTop}px"><ArrowLeftIcon weight="bold" size={24} /></span>
      <span class="count mono">{i + 1} / {STEPS.length}</span>
      <b id="tour-t">{t(`tour.${step.key}.title` as Key)}</b>
      <p>{t(`tour.${step.key}.body` as Key)}</p>
      <div class="acts">
        <button class="btn ghost" type="button" onclick={() => { i = STEPS.length - 1; done(); ui.tour = false; }}>{t('tour.skip')}</button>
        <button class="btn accent" type="button" onclick={next}>{last ? t('tour.finish') : t('new.next')}</button>
      </div>
    </div>
  </div>
{/if}

<style>
  .tour { position: fixed; inset: 0; z-index: 900; overflow: hidden; }
  .spot { position: absolute; box-shadow: 0 0 0 9999px rgba(5, 6, 7, 0.72); outline: 2px solid var(--accent-fill); outline-offset: 0; pointer-events: none; transition: left var(--dur-slow) var(--ease), top var(--dur-slow) var(--ease), width var(--dur-slow) var(--ease), height var(--dur-slow) var(--ease); }
  /* no notched corners here: the bubble and its arrow are never clipped */
  /* as wide as its buttons need (they never run into the edge), between 320 and 440 px */
  .bubble { position: absolute; width: max-content; min-width: 320px; max-width: 440px; display: grid; gap: 6px; padding: 14px 16px; background: var(--ink-2); border: 1px solid var(--line); box-shadow: var(--shadow-float); transition: top var(--dur-slow) var(--ease), left var(--dur-slow) var(--ease); }
  .arrow { position: absolute; left: -36px; color: var(--accent-fill); display: inline-flex; animation: nudge 1.1s ease-in-out infinite; }
  @keyframes nudge { 50% { transform: translateX(-5px); } }
  .count { font-size: var(--fs-xs); color: var(--paper-mute); }
  b { font: 700 var(--fs-lg) var(--font-display); }
  /* the text wraps to the width the title and buttons give, it never widens the bubble */
  p { margin: 0; color: var(--paper-dim); font-size: var(--fs-sm); width: 0; min-width: 100%; }
  .acts { display: flex; justify-content: flex-end; gap: 8px; margin-top: 6px; white-space: nowrap; }
  @media (prefers-reduced-motion: reduce) { .arrow { animation: none; } }
</style>
