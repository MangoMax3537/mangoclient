<script lang="ts">
  // A library skin as a small 3D figure, centred; the flat front view stands in until (or if never) the 3D snapshot is there.
  import SkinFlat from './SkinFlat.svelte';
  import { skinSnapshot } from '../lib/skinSnapshot';

  let { url, slim, label }: { url: string; slim: boolean; label: string } = $props();
  let png = $state<string | null>(null);
  $effect(() => {
    const u = url, s = slim;
    let dead = false;
    png = null;
    void skinSnapshot(u, s).then((p) => { if (!dead) png = p; });
    return () => { dead = true; };
  });
</script>

{#if png}<img class="t3" src={png} alt={label} draggable="false" />{:else}<SkinFlat {url} {slim} scale={4} {label} />{/if}

<style>
  .t3 { display: block; width: 100%; height: 100%; object-fit: contain; object-position: center; }
</style>
