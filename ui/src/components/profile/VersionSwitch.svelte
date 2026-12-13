<script lang="ts">
  // "Change version": every build of one installed project, compatible ones first. A pick installs exactly that build into this instance
  // (through the same dependency preview as an update), so it works as an update, a downgrade or a switch of release channel.
  import { onMount } from 'svelte';
  import CheckIcon from 'phosphor-svelte/lib/CheckIcon';
  import Modal from '../Modal.svelte';
  import ListRowSkeleton from '../skeleton/ListRowSkeleton.svelte';
  import { fmtDate } from '../../lib/format';
  import { errorText, getApi, lang, startInstall, t } from '../../lib/stores.svelte';
  import type { ContentItem, ProfileView, ProjectVersion } from '../../lib/types';

  let { profile, item, onclose }: { profile: ProfileView; item: ContentItem; onclose: () => void } = $props();
  let versions = $state<ProjectVersion[] | null>(null);
  let error = $state('');

  onMount(() => {
    let dead = false;
    getApi().projectVersions({ projectId: item.projectId, profileId: profile.id }).then(
      (v) => { if (!dead) versions = v; },
      (e) => { if (!dead) error = errorText(e); },
    );
    return () => { dead = true; };
  });

  function pick(v: ProjectVersion) {
    onclose();
    startInstall({
      kind: 'content', update: true, scopeProfileId: profile.id, versionId: v.versionId,
      project: { projectId: item.projectId, title: item.title, type: item.type, iconUrl: item.iconUrl },
    });
  }
  const isCurrent = (v: ProjectVersion) => v.versionId === item.versionId;
</script>

<Modal title={t('content.switch.title', { name: item.title })} size="lg" {onclose}>
  {#if error}
    <p class="err">{error}</p>
  {:else if !versions}
    <div class="list" aria-hidden="true"><ListRowSkeleton count={6} rowHeight={52} img={0} /></div>
  {:else if versions.length === 0}
    <p class="hint">{t('content.switch.none')}</p>
  {:else}
    <ul class="list" aria-label={t('content.switch.title', { name: item.title })}>
      {#each versions as v (v.versionId)}
        <li>
          <button type="button" class="row" class:cur={isCurrent(v)} disabled={isCurrent(v) || !v.compatible} onclick={() => pick(v)}>
            <span class="num mono">{v.versionNumber}</span>
            <span class="nm">{v.name}</span>
            <span class="ch {v.type}">{t(`content.channel.${v.type}` as 'content.channel.release')}</span>
            <span class="mc mono" title={v.gameVersions.join(', ')}>{v.gameVersions.slice(0, 2).join(', ')}{v.gameVersions.length > 2 ? ' …' : ''}</span>
            <span class="dt hint">{fmtDate(v.datePublished, lang())}</span>
            <span class="st">
              {#if isCurrent(v)}<CheckIcon weight="bold" size={14} aria-hidden="true" /><span>{t('content.switch.current')}</span>
              {:else if !v.compatible}<span class="hint">{t('content.switch.incompatible')}</span>{/if}
            </span>
          </button>
        </li>
      {/each}
    </ul>
  {/if}
  {#snippet footer()}<button class="btn ghost" type="button" onclick={onclose}>{t('common.cancel')}</button>{/snippet}
</Modal>

<style>
  .list { list-style: none; margin: 0; padding: 0; max-height: 380px; overflow: auto; border: 1px solid var(--line); background: var(--ink-1); }
  li + li { border-top: 1px solid var(--line-soft); }
  .row { display: grid; grid-template-columns: minmax(90px, 1.1fr) minmax(0, 1.6fr) 64px minmax(0, 1fr) 84px 96px; gap: 10px; align-items: center; width: 100%; height: 52px; padding: 0 12px; text-align: left; }
  .row:hover:not(:disabled) { background: var(--ink-3); }
  .row:disabled:not(.cur) { opacity: 0.5; }
  .row.cur { background: var(--ink-2); }
  .num { font-size: 13px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .nm { color: var(--paper-dim); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .ch { font-size: 11.5px; padding: 1px 6px; background: var(--ink-4); color: var(--paper-dim); text-align: center; }
  .ch.release { color: var(--leaf); }
  .ch.beta { color: var(--mango); }
  .ch.alpha { color: var(--tomato); }
  .mc { color: var(--paper-mute); font-size: 12.5px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .dt { font-size: var(--fs-xs); }
  .st { display: inline-flex; align-items: center; gap: 4px; justify-content: flex-end; color: var(--accent-fill); font-size: var(--fs-sm); }
</style>
