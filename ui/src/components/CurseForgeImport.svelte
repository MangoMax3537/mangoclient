<script lang="ts">
  // "Import -> From the CurseForge app": the instances the app installed on this computer (docs/ipc.md Part 9,
  // `curseforge_instances`). Choosing one hands its folder to the usual import plan; nothing is downloaded.
  import CaretRightIcon from 'phosphor-svelte/lib/CaretRightIcon';
  import FolderOpenIcon from 'phosphor-svelte/lib/FolderOpenIcon';
  import Modal from './Modal.svelte';
  import Tile from './Tile.svelte';
  import Skeleton from './skeleton/Skeleton.svelte';
  import SkeletonRegion from './skeleton/SkeletonRegion.svelte';
  import { BusyGate } from '../lib/loadState.svelte';
  import { closeCurseForgeImport, importCurseForge, pf, pickCurseForgeFolder } from '../lib/portability.svelte';
  import { t, tp } from '../lib/stores.svelte';
  import type { CurseForgeInstance } from '../lib/types';

  const cf = $derived(pf.cf);
  const gate = new BusyGate();
  $effect(() => { gate.update(!!cf?.loading); return () => gate.destroy(); });

  const loaderText = (i: CurseForgeInstance): string =>
    i.loader === 'vanilla' ? t('profile.vanilla') : `${i.loader} ${i.loaderVersion ?? ''}`.trim();
</script>

{#if cf}
  <Modal title={t('import.cf.title')} onclose={closeCurseForgeImport} size="lg">
    <p class="hint intro">{t('import.cf.intro')}</p>

    {#if cf.loading}
      {#if gate.show}
        <SkeletonRegion class="skl-cf">
          {#each [0, 1, 2] as i (i)}<Skeleton variant="box" w="100%" h={56} radius={0} />{/each}
        </SkeletonRegion>
      {/if}
    {:else if cf.error}
      <p class="err box" role="alert">{cf.error}</p>
    {:else if cf.list.length === 0}
      <div class="empty">
        <h3>{t('import.cf.none')}</h3>
        <p class="hint">{t('import.cf.noneHint')}</p>
      </div>
    {:else}
      <ul class="list">
        {#each cf.list as inst (inst.path)}
          <li>
            <button class="row nb" type="button" title={inst.path} aria-label={t('import.cf.import', { name: inst.name })} onclick={() => importCurseForge(inst)}>
              <Tile kind="mod" id={inst.path} src={null} size={40} radius={0} />
              <span class="txt">
                <span class="name">{inst.name}</span>
                <ul class="facts">
                  <li>{inst.mcVersion}</li>
                  <li>{loaderText(inst)}</li>
                  <li>{tp('import.cf.mods', inst.modCount)}</li>
                </ul>
              </span>
              <CaretRightIcon weight="bold" size={16} aria-hidden="true" />
            </button>
          </li>
        {/each}
      </ul>
    {/if}

    {#snippet footer()}
      <button class="btn" type="button" onclick={pickCurseForgeFolder}><FolderOpenIcon weight="bold" size={16} aria-hidden="true" />{t('import.cf.pick')}</button>
      <button class="btn ghost" type="button" onclick={closeCurseForgeImport}>{t('import.cancel')}</button>
    {/snippet}
  </Modal>
{/if}

<style>
  .intro { margin: 0 0 14px; }
  .list { list-style: none; margin: 0; padding: 0; display: grid; gap: 8px; max-height: min(52vh, 420px); overflow: auto; }
  .row {
    --n: var(--notch-s); --fill: var(--ink-2);
    width: 100%; display: flex; align-items: center; gap: 12px; padding: 8px 12px; text-align: left;
    color: var(--paper-dim); transition: color var(--dur) var(--ease);
  }
  .row:hover { --fill: var(--ink-3); color: var(--paper); }
  .txt { flex: 1; min-width: 0; display: grid; gap: 2px; }
  .name { color: var(--paper); font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .facts { font-size: var(--fs-sm); color: var(--paper-mute); text-transform: capitalize; }
  .empty { padding: 12px 0 4px; display: grid; gap: 6px; }
  .empty h3 { font-size: var(--fs-lg); }
  .empty p { margin: 0; }
  .box { margin: 0; padding: 8px 12px; border: 1px solid color-mix(in srgb, var(--tomato) 45%, transparent); background: color-mix(in srgb, var(--tomato) 10%, transparent); color: var(--paper); }
  :global(.skl-cf) { display: grid; gap: 8px; }
</style>
