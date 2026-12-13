<script lang="ts">
  // What is new in this version: the CHANGELOG.md section of the running version, opened from the version in the title bar.
  import Modal from './Modal.svelte';
  import { releaseNotes } from '../lib/changelog';
  import { renderMarkdown } from '../lib/richMarkdown';
  import { app, t } from '../lib/stores.svelte';

  let { onclose }: { onclose: () => void } = $props();
  const notes = releaseNotes(app.version ?? '');
</script>

<Modal title={t('changelog.title', { version: app.version ?? '' })} size="lg" {onclose}>
  {#if notes.length === 0}
    <p class="hint">{t('changelog.none')}</p>
  {:else}
    {#each notes as n, i (`${i}:${n.title}`)}
      {#if i > 0}<h3>{n.title}</h3>{/if}
      <!-- sanitized in lib/richMarkdown.ts -->
      <div class="md">{@html renderMarkdown(n.body)}</div>
    {/each}
  {/if}
</Modal>

<style>
  h3 { margin: 18px 0 8px; font: 700 var(--fs-lg) var(--font-display); }
  .md { color: var(--paper-dim); line-height: 1.55; }
  .md :global(ul) { margin: 0; padding-left: 20px; display: grid; gap: 8px; }
  .md :global(p) { margin: 0 0 10px; }
  .md :global(strong) { color: var(--paper); }
  .md :global(code) { font-family: var(--font-mono); font-size: 0.92em; background: var(--ink-3); padding: 1px 4px; }
</style>
