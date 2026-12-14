<script lang="ts">
  // The front of a Mojang cape from its texture (a data URL the game fetched from textures.minecraft.net), like the launcher's
  // CapeThumb, without the launcher's stores. A plain grey box until it is drawn.
  import { drawCapeFront } from '../lib/skinFlat';
  let { url }: { url: string } = $props();
  let canvas: HTMLCanvasElement | undefined = $state();
  let ready = $state(false);
  $effect(() => {
    const u = url;
    if (!canvas) return;
    ready = false;
    const img = new Image();
    img.onload = () => { const c = canvas?.getContext('2d'); if (c) { drawCapeFront(c, img, 6); ready = true; } };
    img.src = u;
    return () => { img.onload = null; };
  });
</script>

<canvas bind:this={canvas} class:ready width={60} height={96}></canvas>

<style>
  canvas { width: 60px; height: 96px; image-rendering: pixelated; background: var(--ink-3); }
  canvas.ready { background: none; }
</style>
