<script lang="ts">
  // A creator's profile in the side panel, like a project's (ProjectDrawer): avatar, name, bio, their downloads, their projects (a
  // click opens one), and their page at the source. From the source the project came from: Modrinth today, CurseForge later.
  import DownloadSimpleIcon from 'phosphor-svelte/lib/DownloadSimpleIcon';
  import ArrowSquareOutIcon from 'phosphor-svelte/lib/ArrowSquareOutIcon';
  import Modal from './Modal.svelte';
  import Tile from './Tile.svelte';
  import LoadError from './LoadError.svelte';
  import DrawerSkeleton from './skeleton/DrawerSkeleton.svelte';
  import { createLoadState } from '../lib/loadState.svelte';
  import { fmtCompact } from '../lib/format';
  import type { Key } from '../lib/i18n';
  import { getApi, lang, t, tp } from '../lib/stores.svelte';
  import type { AuthorProfile, ProjectHit } from '../lib/types';

  interface Props {
    /** Where the project came from (`modrinth`). */
    source: string;
    /** The creator's name as the project lists it. */
    name: string;
    onopen: (hit: ProjectHit) => void;
    onclose: () => void;
  }
  let { source, name, onopen, onclose }: Props = $props();
  const load = createLoadState<AuthorProfile>({ isEmpty: () => false });
  const a = $derived(load.data);

  $effect(() => {
    const src = source, who = name;
    load.run(() => getApi().authorProfile({ source: src, name: who }));
    return () => load.cancel();
  });

  const sourceName = $derived(source === 'modrinth' ? 'Modrinth' : source);
</script>

<Modal variant="drawer" title={a?.name ?? name} {onclose} fixedBody>
  {#if a}
    <div class="top">
      <Tile kind="account" id={a.id} src={a.avatarUrl} size={72} radius={10} alt={a.name} />
      <div class="meta">
        {#if a.bio}<p class="d">{a.bio}</p>{/if}
        <div class="stats mono">
          <span><DownloadSimpleIcon weight="bold" size={14} aria-hidden="true" />{fmtCompact(a.downloads, lang())}</span>
          <span>{tp('author.projects', a.projects.length)}</span>
        </div>
      </div>
    </div>
    <div class="cta">
      <button class="btn" type="button" onclick={() => void getApi().openExternal({ url: a.url }).catch(() => {})}>
        <ArrowSquareOutIcon weight="bold" size={16} aria-hidden="true" />{t('author.openOn', { source: sourceName })}
      </button>
    </div>
    <h3 class="sub">{t('author.projectsTitle')}</h3>
    <ul class="list">
      {#each a.projects as p (p.projectId)}
        <li>
          <button class="row" type="button" onclick={() => onopen(p)}>
            <Tile kind="mod" id={p.projectId} src={p.iconUrl} size={44} radius={8} />
            <span class="txt">
              <b>{p.title}</b>
              {#if p.description}<span class="hint">{p.description}</span>{/if}
            </span>
            <span class="side">
              <span class="kind">{t(`author.kind.${p.type}` as Key)}</span>
              <span class="dl mono"><DownloadSimpleIcon weight="bold" size={12} aria-hidden="true" />{fmtCompact(p.downloads, lang())}</span>
            </span>
          </button>
        </li>
      {:else}
        <li class="hint">{t('author.none')}</li>
      {/each}
    </ul>
  {:else if load.phase === 'error'}
    <LoadError compact error={load.error} onretry={() => load.retry()} />
  {:else if load.showSkeleton}
    <DrawerSkeleton />
  {/if}
</Modal>

<style>
  .top { display: flex; gap: 14px; }
  .meta { display: grid; gap: 6px; min-width: 0; align-content: center; }
  .d { margin: 0; color: var(--paper-dim); white-space: pre-line; }
  .stats { display: flex; flex-wrap: wrap; gap: 12px; font-size: 13px; color: var(--paper-dim); }
  .stats span { display: inline-flex; align-items: center; gap: 5px; }
  .cta { display: flex; align-items: center; gap: 12px; margin: 14px 0; }
  .sub { font-size: var(--fs-lg); margin: 6px 0 8px; }
  .list { list-style: none; margin: 0; padding: 0; display: grid; gap: 2px; }
  .row { width: 100%; display: flex; align-items: center; gap: 12px; padding: 8px 10px; text-align: left; color: var(--paper); transition: background var(--dur) var(--ease); }
  .row:hover { background: var(--ink-3); }
  .txt { flex: 1; min-width: 0; display: grid; gap: 2px; }
  .txt b { font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .txt .hint { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .side { flex: none; display: grid; justify-items: end; gap: 2px; font-size: var(--fs-sm); color: var(--paper-mute); }
  .dl { display: inline-flex; align-items: center; gap: 4px; }
</style>
