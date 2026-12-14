<script lang="ts">
  // The in-game menu's wallpaper: the launcher's background, blurred and dimmed, crossfading like the launcher's when it changes.
  // The blur is done once per picture into a small canvas (the picture drawn at a fraction of the window's size, blurred, then shown
  // stretched), not as a CSS filter: Chromium in the game renders off screen, and a live blur over the whole window was paid again
  // for every frame the page drew.
  import { onDestroy } from 'svelte';
  import { FADE_MS } from '../lib/bgCycle';
  import { reducedMotion } from '../lib/motion';

  let { url, blur, dim }: { url: string | null; blur: number; dim: number } = $props();

  type Layer = { id: number; canvas: HTMLCanvasElement; shown: boolean };
  let layers = $state<Layer[]>([]);
  let box: HTMLElement | undefined = $state();
  let seq = 0;
  let current = '';
  const timers = new Set<ReturnType<typeof setTimeout>>();

  /** The picture as the window shows it (cover), blurred, at most 640 px wide: the blur hides the low resolution. */
  async function paint(src: string, blurPx: number): Promise<HTMLCanvasElement | null> {
    const img = new Image();
    img.decoding = 'async';
    img.src = src;
    try { await img.decode(); } catch { return null; }
    const w = Math.max(1, box?.clientWidth ?? 1180), h = Math.max(1, box?.clientHeight ?? 760);
    const cw = Math.min(640, w), scale = cw / w, ch = Math.max(1, Math.round(h * scale));
    const c = document.createElement('canvas');
    c.width = cw; c.height = ch;
    const ctx = c.getContext('2d');
    if (!ctx) return null;
    const b = blurPx * scale;
    // cover the canvas plus a margin of the blur's reach, so its edges blur real picture and not the transparent outside
    const m = b * 3;
    const k = Math.max((cw + 2 * m) / img.naturalWidth, (ch + 2 * m) / img.naturalHeight);
    const dw = img.naturalWidth * k, dh = img.naturalHeight * k;
    ctx.filter = b > 0 ? `blur(${b.toFixed(2)}px)` : 'none';
    ctx.drawImage(img, (cw - dw) / 2, (ch - dh) / 2, dw, dh);
    return c;
  }

  $effect(() => {
    const src = url, b = blur;
    const key = src ? `${src}|${b}` : '';
    if (key === current) return;
    current = key;
    const my = ++seq;
    if (!src) { layers = []; return; }
    void paint(src, b).then((canvas) => {
      if (my !== seq || !canvas) return;
      const layer: Layer = { id: my, canvas, shown: false };
      layers = [...layers, layer];
      const calm = reducedMotion() || layers.length === 1;
      // next frame: fade in (the first picture and reduced motion appear at once); when it is in, the ones under it go
      requestAnimationFrame(() => requestAnimationFrame(() => {
        const l = layers.find((x) => x.id === my);
        if (l) l.shown = true;
        const t = setTimeout(() => { timers.delete(t); layers = layers.filter((x) => x.id >= my); }, calm ? 0 : FADE_MS + 60);
        timers.add(t);
      }));
    });
  });
  onDestroy(() => { for (const t of timers) clearTimeout(t); });

  const host = (canvas: HTMLCanvasElement) => (el: HTMLElement) => { el.appendChild(canvas); return () => canvas.remove(); };
</script>

<div class="wall" bind:this={box} aria-hidden="true">
  {#each layers as l (l.id)}
    <div class="layer" class:shown={l.shown} class:first={layers[0] === l} {@attach host(l.canvas)}></div>
  {/each}
</div>
<div class="scrim" aria-hidden="true" style:--dim={dim}></div>

<style>
  .wall, .scrim { position: absolute; inset: 1px; z-index: 0; clip-path: polygon(0 0, calc(100% - 13px) 0, 100% 13px, 100% 100%, 13px 100%, 0 calc(100% - 13px)); }
  .layer { position: absolute; inset: 0; opacity: 0; transition: opacity 1.8s ease-in-out; /* the launcher's crossfade (AppBackground .slot.in) */ }
  .layer.shown, .layer.first { opacity: 1; }
  .layer :global(canvas) { display: block; width: 100%; height: 100%; }
  .scrim { background: rgba(11, 12, 14, var(--dim)); }
  @media (prefers-reduced-motion: reduce) { .layer { transition: none; } }
</style>
