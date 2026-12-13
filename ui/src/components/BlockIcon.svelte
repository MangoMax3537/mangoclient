<script lang="ts">
  import type { BlockFace } from '../lib/types';
  import { cubeGeometry, drawCube, type FaceSource } from '../lib/blockCube';
  import { loadTexture } from '../lib/skinTexture';

  interface Props {
    /** Face image URLs (mangoimg://block/<id>/<face>). */
    faces: Record<BlockFace, string>;
    size?: number;
    fill?: boolean;
    radius?: number;
    /** Notched corner size in px (signature shape). Overrides radius. */
    notch?: number;
    /** CSS colour (a token like `var(--sky)` or the instance colour) the tile surface is derived from. */
    tint?: string | null;
    label?: string;
    /** Just the cube, as large as fits: no tile, no shadow, no grey box while loading (an inline glyph, e.g. the Vanilla loader). */
    bare?: boolean;
    /** Called when a face image cannot be loaded. */
    onfail?: () => void;
  }
  let { faces, size = 40, fill = false, radius = 6, notch = 0, tint = null, label = '', bare = false, onfail }: Props = $props();

  // The tile is a plain grey box until all three faces have loaded, then the cube (drawn texel by texel, lib/blockCube.ts) fades in.
  let box: HTMLSpanElement | undefined = $state();
  let canvas: HTMLCanvasElement | undefined = $state();
  let imgs = $state<Record<BlockFace, FaceSource> | null>(null);
  let w = $state(0), h = $state(0);
  const FIT = $derived(bare ? 0.866 : 0.62);
  const LIFT = $derived(bare ? 0 : 0.04);
  const ready = $derived(!!imgs && w > 0);
  const geo = $derived(cubeGeometry(w, h, FIT, LIFT));

  let seq = 0;
  $effect(() => {
    const my = ++seq;
    const urls = [faces.top, faces.left, faces.right];
    imgs = null;
    Promise.all(urls.map((u) => loadTexture(u, { allowPlain: true }))).then(
      ([top, left, right]) => { if (my === seq) imgs = { top: top.source, left: left.source, right: right.source } as Record<BlockFace, FaceSource>; },
      () => { if (my === seq) onfail?.(); },
    );
  });
  $effect(() => {
    if (!box) return;
    w = box.clientWidth; h = box.clientHeight;
    if (typeof ResizeObserver === 'undefined') return;
    const ro = new ResizeObserver(() => { if (box) { w = box.clientWidth; h = box.clientHeight; } });
    ro.observe(box);
    return () => ro.disconnect();
  });
  $effect(() => {
    if (!canvas || !imgs || !w || !h) return;
    const dpr = window.devicePixelRatio || 1;
    canvas.width = Math.round(w * dpr); canvas.height = Math.round(h * dpr);
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    drawCube(ctx, w, h, FIT, LIFT, imgs);
  });
</script>

<span
  bind:this={box} class="bt" class:bare class:notch={notch > 0} style:--n="{notch}px" style:--tint={tint}
  style:width={fill ? '100%' : `${size}px`} style:height={fill ? '100%' : `${size}px`}
  role={label ? 'img' : undefined} aria-label={label || undefined} aria-hidden={label ? undefined : 'true'}
>
  {#if !ready && !bare}<span class="skel fill" aria-hidden="true"></span>{/if}
  <span class="scene" class:ready>
    {#if !bare}<span class="shadow" style:left="{geo.x0 - geo.hw * 0.12}px" style:width="{geo.hw * 2.24}px" style:top="{geo.y0 + geo.a * 1.5}px" style:height="{geo.a * 0.7}px"></span>{/if}
    <canvas bind:this={canvas} class="cube"></canvas>
  </span>
</span>

<style>
  .bt {
    display: block; flex: none; position: relative; overflow: hidden; container-type: size;
    background:
      radial-gradient(72% 62% at 50% 44%, color-mix(in srgb, var(--tint, var(--sky)) 26%, transparent), transparent 72%),
      color-mix(in srgb, var(--ink-3) 80%, var(--tint, var(--sky)));
 }
  .bt.bare { background: none; }
  .fill { position: absolute; inset: 0; display: block; }
  .scene { position: absolute; inset: 0; opacity: 0; transition: opacity var(--dur) var(--ease); }
  .scene.ready { opacity: 1; }
  .cube { position: absolute; inset: 0; width: 100%; height: 100%; display: block; transition: transform var(--dur) var(--ease); }
  .shadow {
    position: absolute;
    background: radial-gradient(closest-side, rgba(0, 0, 0, 0.5), rgba(0, 0, 0, 0.18) 62%, transparent);
    transition: transform var(--dur) var(--ease), opacity var(--dur) var(--ease);
  }
  .bt:hover .cube, :global(:is(button, .card, li):hover) .bt .cube { transform: translateY(-6cqmin); }
  .bt:hover .shadow, :global(:is(button, .card, li):hover) .bt .shadow { transform: scale(0.88); opacity: 0.7; }
  @media (prefers-reduced-motion: reduce) { .cube, .shadow { transition: none; } }
</style>
