<script lang="ts">
  // A loader's logo at icon size. Vanilla Minecraft is a grass block, read from the user's own Minecraft files like every block icon.
  // The loaders' logos are the official files in src/assets/loaders/<loader>.(svg|png); until one is there, a Phosphor glyph stands in.
  import PuzzlePieceIcon from 'phosphor-svelte/lib/PuzzlePieceIcon';
  import CubeIcon from 'phosphor-svelte/lib/CubeIcon';
  import BlockIcon from './BlockIcon.svelte';
  import { findBlock } from '../lib/instanceIcon';
  import { loaderLogo } from '../lib/loaderLogo';
  import { blocks } from '../lib/stores.svelte';
  import type { Loader } from '../lib/types';

  let { loader, size = 16 }: { loader: Loader | string; size?: number; weight?: string } = $props();
  const dirt = $derived(loader === 'vanilla' ? findBlock(blocks.status, 'grass_block') : null);
  const logo = $derived(loaderLogo(loader));
</script>

<span class="li" style:width="{size}px" style:height="{size}px" aria-hidden="true">
  {#if loader === 'vanilla'}
    {#if dirt}<BlockIcon faces={dirt.faces} size={size} radius={0} bare />{:else}<CubeIcon weight="bold" {size} />{/if}
  {:else if logo}<img src={logo} alt="" draggable="false" class:px={loader === 'fabric' || loader === 'neoforge'} />
  {:else}<PuzzlePieceIcon weight="bold" {size} />{/if}
</span>

<style>
  .li { display: inline-grid; place-items: center; flex: none; vertical-align: middle; }
  img { width: 100%; height: 100%; object-fit: contain; }
  /* pixel-art logos stay crisp */
  img.px { image-rendering: pixelated; }
</style>
