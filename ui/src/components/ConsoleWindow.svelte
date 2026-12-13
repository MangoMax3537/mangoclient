<script lang="ts">
  // Content of the separate console window (opened with ?console=<profile id>): just the console, full height.
  import { onMount, untrack } from 'svelte';
  import Console from './Console.svelte';
  import { attachConsoleWindow } from '../lib/consoleWindow';
  import type { Lang } from '../lib/i18n';
  import { consoleWin } from '../lib/stores.svelte';

  let { profileId, language }: { profileId: string; language: Lang } = $props();
  untrack(() => { consoleWin.lang = language; }); // before the first render, so the first paint is already in the right language
  onMount(() => {
    let off: (() => void) | undefined;
    void attachConsoleWindow(profileId, language).then((o) => { off = o; });
    return () => off?.();
  });
</script>

<div class="win"><Console {profileId} fill /></div>

<style>
  .win { height: 100%; display: flex; padding: 8px; background: var(--ink-0); }
  .win :global(.console) { flex: 1; }
</style>
