<script lang="ts">
  import { untrack } from 'svelte';
  import DownloadSimpleIcon from 'phosphor-svelte/lib/DownloadSimpleIcon';
  import HeartIcon from 'phosphor-svelte/lib/HeartIcon';
  import Modal from './Modal.svelte';
  import Seg from './Seg.svelte';
  import CaretRightIcon from 'phosphor-svelte/lib/CaretRightIcon';
  import { compareVersions, parseVersion } from '../lib/wallpapers';
  import Tile from './Tile.svelte';
  import Img from './Img.svelte';
  import LoadError from './LoadError.svelte';
  import DrawerSkeleton from './skeleton/DrawerSkeleton.svelte';
  import ListRowSkeleton from './skeleton/ListRowSkeleton.svelte';
  import { createLoadState } from '../lib/loadState.svelte';
  import { fallbackImage } from '../lib/fallbackImage';
  import { fmtCompact, fmtDate } from '../lib/format';
  import { renderMarkdown } from '../lib/richMarkdown';
  import type { Key } from '../lib/i18n';
  import { getApi, lang, t, tp } from '../lib/stores.svelte';
  import type { ContentItem, ProfileView, ProjectDetail, ProjectHit, ProjectVersion } from '../lib/types';

  interface Props {
    hit: ProjectHit;
    scope: ProfileView | null;
    installed: ContentItem | null;
    busy: boolean;
    progress: number;
    oninstall: (versionId?: string) => void;
    onclose: () => void;
    /** Which tab opens first. */
    tab?: 'about' | 'versions';
    /** Opens the creator's profile (the author line is a link then). */
    onauthor?: (author: string) => void;
  }
  let { hit, scope, installed, busy, progress, oninstall, onclose, tab: startTab = 'about', onauthor }: Props = $props();
  let tab = $state<'about' | 'versions'>(untrack(() => startTab));
  const detailLoad = createLoadState<ProjectDetail>({ isEmpty: () => false });
  const versLoad = createLoadState<ProjectVersion[]>({ isEmpty: () => false });
  const detail = $derived(detailLoad.data);
  const versions = $derived(versLoad.data);
  let shot = $state(0);

  $effect(() => {
    const id = hit.projectId;
    shot = 0;
    const api = getApi();
    detailLoad.run(() => api.projectDetail({ projectId: id }));
    versLoad.run(() => api.projectVersions({ projectId: id, ...(scope && hit.type !== 'modpack' ? { profileId: scope.id } : {}) }));
    return () => { detailLoad.cancel(); versLoad.cancel(); };
  });

  const bodyHtml = $derived(detail ? renderMarkdown(detail.body) : '');
  /** Links in the description never navigate the window: they open in the system browser, through the backend's allow-list. */
  function linkOpener(node: HTMLElement) {
    const click = (e: MouseEvent) => {
      const a = (e.target as HTMLElement).closest('a');
      if (!a) return;
      e.preventDefault();
      const url = a.getAttribute('href');
      if (url) void getApi().openExternal({ url }).catch(() => {});
    };
    node.addEventListener('click', click);
    return { destroy: () => node.removeEventListener('click', click) };
  }
  const canInstall = true;
  // the header uses the full detail once it is there (opened from an instance's list the hit only carries id, title and icon)
  const h = $derived<ProjectHit>(detail ?? hit);
  /** For an instance: only the builds that run there. Without one: every build, grouped by Minecraft version (newest first). */
  const scoped = $derived(!!scope && hit.type !== 'modpack');
  const forScope = $derived((versions ?? []).filter((v) => v.compatible));
  const mcCmp = (a: string, b: string) => { const x = parseVersion(a), y = parseVersion(b); return x && y ? compareVersions(y, x) : x ? -1 : y ? 1 : b.localeCompare(a); };
  const byMc = $derived.by(() => {
    const m = new Map<string, ProjectVersion[]>();
    for (const v of versions ?? []) for (const g of v.gameVersions) { const l = m.get(g); if (l) l.push(v); else m.set(g, [v]); }
    return [...m.entries()].sort((a, b) => mcCmp(a[0], b[0]));
  });
  const tabs = $derived([{ value: 'about', label: t('drawer.about') }, { value: 'versions', label: t('drawer.versions') }]);
</script>

{#snippet vrow(v: ProjectVersion)}
  {@const cur = !!installed && installed.versionId === v.versionId}
  <li>
    <div class="vm">
      <b class="mono">{v.versionNumber}</b>
      <span class="tag {v.type}">{t(`drawer.vtype.${v.type}` as Key)}</span>
      <div class="hint mono">{v.loaders.join(', ')} &middot; {fmtDate(v.datePublished, lang())}</div>
    </div>
    <button class="btn" type="button" disabled={busy || cur} onclick={() => oninstall(v.versionId)} aria-label="{cur ? t('drawer.installedV') : t('drawer.installVersion')} {v.versionNumber}">{cur ? t('drawer.installedV') : t('drawer.installVersion')}</button>
  </li>
{/snippet}

<Modal variant="drawer" title={h.title} {onclose} fixedBody>
  <div class="top">
    <Tile kind="mod" id={hit.projectId} src={h.iconUrl ?? hit.iconUrl} size={72} radius={10} />
    <div class="meta">
      {#if h.author}{#if onauthor}<button class="hint au" type="button" aria-label={t('author.show', { author: h.author })} onclick={() => onauthor(h.author)}>{t('discover.by', { author: h.author })}</button>{:else}<div class="hint">{t('discover.by', { author: h.author })}</div>{/if}{/if}
      {#if h.description}<p class="d">{h.description}</p>{/if}
      {#if h.dateModified}<div class="stats mono">
        <span><DownloadSimpleIcon weight="bold" size={14} aria-hidden="true" />{fmtCompact(h.downloads, lang())}</span>
        <span><HeartIcon weight="bold" size={14} aria-hidden="true" />{fmtCompact(h.follows, lang())}</span>
        <span>{t('drawer.updated', { date: fmtDate(h.dateModified, lang()) })}</span>
      </div>{/if}
    </div>
  </div>
  <div class="cta">
    <button class="btn accent" type="button" disabled={busy || !canInstall || (!!installed && !installed.updateAvailable && hit.type !== 'modpack')} onclick={() => oninstall()}>
      {busy ? `${t('discover.btn.installing')} ${progress}%` : installed ? (installed.updateAvailable ? t('discover.btn.update') : t('discover.btn.installed')) : hit.type === 'modpack' ? t('drawer.installPack') : t('discover.btn.install')}
    </button>
    {#if hit.type !== 'modpack' && scope}<span class="hint">{t('discover.installingTo')} <b>{scope.name}</b></span>{:else if hit.type !== 'modpack'}<span class="hint">{t('drawer.pickNext')}</span>{/if}
  </div>

  <div class="tabs"><Seg options={tabs} value={tab} label={h.title} role="tablist" idPrefix="pdt" onchange={(v) => (tab = v as 'about' | 'versions')} /></div>

  <div class="panel" role="tabpanel" aria-labelledby="pdt-{tab}">
  {#if tab === 'about'}
  {#if detail}
    {#if detail.gallery.length}
      <section aria-label={t('drawer.gallery')}>
        <div class="big"><Img src={detail.gallery[shot]} alt={t('drawer.galleryAlt', { n: shot + 1, title: hit.title })} fallback={fallbackImage('mod', hit.projectId, 512)} /></div>
        <ul class="thumbs">
          {#each detail.gallery as g, i (`${i}:${g}`)}
            <li><button type="button" class:on={i === shot} aria-label={t('drawer.galleryAlt', { n: i + 1, title: hit.title })} aria-pressed={i === shot} onclick={() => (shot = i)}><Img src={g} lazy fallback={fallbackImage('mod', hit.projectId, 128)} /></button></li>
          {/each}
        </ul>
      </section>
    {/if}
    <!-- sanitized in lib/richMarkdown.ts (allow-listed tags, own image protocol only, inert links) -->
    <section class="body md" aria-label={t('drawer.about')} use:linkOpener>{@html bodyHtml}</section>
    <dl class="facts">
      {#if detail.license}<div><dt>{t('drawer.license')}</dt><dd>{detail.license}</dd></div>{/if}
      {#if detail.sourceUrl}<div><dt>{t('drawer.source')}</dt><dd class="mono">{detail.sourceUrl}</dd></div>{/if}
      {#if detail.issuesUrl}<div><dt>{t('drawer.issues')}</dt><dd class="mono">{detail.issuesUrl}</dd></div>{/if}
    </dl>
  {:else if detailLoad.phase === 'error'}
    <LoadError compact error={detailLoad.error} onretry={() => detailLoad.retry()} />
  {:else if detailLoad.showSkeleton}
    <DrawerSkeleton />
  {/if}

  {:else}
  <section class="vsec">
    {#if versLoad.phase === 'error'}
      <LoadError compact error={versLoad.error} onretry={() => versLoad.retry()} />
    {:else if versions === null}
      {#if versLoad.showSkeleton}<ListRowSkeleton count={4} img={18} padding="8px 0" gap={10} bars={[{ w: '30%', h: 13 }, { w: '62%', h: 10 }]} tail={92} />{/if}
    {:else if scoped}
      <h3 class="eyebrow">{t('drawer.forProfile', { name: scope?.name ?? '', v: scope?.mcVersion ?? '' })}</h3>
      {#if forScope.length === 0}<p class="hint">{t('drawer.noVersions')}</p>
      {:else}<ul class="vers">{#each forScope as v (v.versionId)}{@render vrow(v)}{/each}</ul>{/if}
    {:else if versions.length === 0}
      <p class="hint">{t('drawer.noVersions')}</p>
    {:else}
      <div class="mcs">
        {#each byMc as [mc, list], i (mc)}
          <details open={i === 0}>
            <summary><CaretRightIcon weight="bold" size={14} aria-hidden="true" /><b class="mono">{mc}</b><span class="hint">{tp('drawer.nForMc', list.length)}</span></summary>
            <ul class="vers">{#each list as v (v.versionId)}{@render vrow(v)}{/each}</ul>
          </details>
        {/each}
      </div>
    {/if}
  </section>
  {/if}
  </div>
</Modal>

<style>
  .top { display: flex; gap: 14px; }
  .au { justify-self: start; text-align: left; transition: color var(--dur) var(--ease); }
  .au:hover { color: var(--mango); text-decoration: underline; text-underline-offset: 2px; }
  .meta { display: grid; gap: 4px; min-width: 0; }
  .d { margin: 0; color: var(--paper-dim); }
  .stats { display: flex; flex-wrap: wrap; gap: 12px; font-size: 13px; color: var(--paper-dim); }
  .stats span { display: inline-flex; align-items: center; gap: 5px; }
  .cta { display: flex; align-items: center; gap: 12px; margin: 14px 0; }
  section { margin-top: 16px; }
  .big { width: 100%; aspect-ratio: 16 / 9; border: 1px solid var(--line); background: var(--ink-1); overflow: hidden; }
  .thumbs { display: flex; gap: 6px; list-style: none; margin: 8px 0 0; padding: 0; overflow: auto; }
  .thumbs button { width: 84px; aspect-ratio: 16 / 9; overflow: hidden; border: 2px solid transparent; }
  .thumbs button.on { border-color: var(--mango); }
  .md :global(p) { margin: 0 0 10px; color: var(--paper-dim); }
  .md :global(h1), .md :global(h2), .md :global(h3), .md :global(h4), .md :global(h5), .md :global(h6) { margin: 16px 0 8px; font-family: var(--font-display); color: var(--paper); line-height: 1.2; }
  .md :global(h1) { font-size: 22px; } .md :global(h2) { font-size: 19px; } .md :global(h3) { font-size: 17px; } .md :global(h4), .md :global(h5), .md :global(h6) { font-size: 15px; }
  .md :global(ul), .md :global(ol) { margin: 0 0 10px; padding-left: 22px; color: var(--paper-dim); }
  .md :global(li) { margin: 2px 0; }
  .md :global(a) { color: var(--mango); text-decoration: underline; text-underline-offset: 2px; }
  .md :global(strong), .md :global(b) { color: var(--paper); }
  .md :global(code) { font-family: var(--font-mono); font-size: 12.5px; background: var(--ink-4); padding: 1px 5px; }
  .md :global(pre) { margin: 0 0 10px; padding: 10px 12px; background: var(--ink-1); border: 1px solid var(--line); font-size: 12.5px; overflow: auto; }
  .md :global(pre code) { background: none; padding: 0; }
  .md :global(blockquote) { margin: 0 0 10px; padding: 4px 12px; border-left: 3px solid var(--line); color: var(--paper-mute); }
  .md :global(hr) { border: 0; border-top: 1px solid var(--line); margin: 14px 0; }
  .md :global(img) { max-width: 100%; height: auto; vertical-align: middle; }
  .md :global(center), .md :global([align='center']) { text-align: center; display: block; }
  .md :global(table) { display: block; max-width: 100%; overflow-x: auto; border-collapse: collapse; margin: 0 0 12px; font-size: 13px; }
  .md :global(th), .md :global(td) { border: 1px solid var(--line); padding: 5px 9px; text-align: left; vertical-align: top; color: var(--paper-dim); }
  .md :global(th) { background: var(--ink-3); color: var(--paper); font-weight: 600; }
  .md :global(details) { margin: 0 0 10px; border: 1px solid var(--line); padding: 6px 10px; }
  .md :global(summary) { font-weight: 600; color: var(--paper); }
  .md :global(input[type='checkbox']) { margin-right: 6px; }
  .facts { margin: 12px 0 0; display: grid; gap: 4px; }
  .facts div { display: flex; gap: 12px; }
  dt { width: 80px; flex: none; color: var(--paper-mute); font-size: 13px; }
  dd { margin: 0; font-size: 13px; overflow-wrap: anywhere; }
  /* head (icon, text, install, tabs) stays; only the tab panel scrolls */
  .top, .cta, .tabs { flex: none; }
  .tabs { margin-top: 4px; }
  .panel { flex: 1 1 0; min-height: 0; overflow: auto; margin: 4px -20px 0; padding: 0 20px 16px; }
  .vsec { margin-top: 12px; }
  h3.eyebrow { margin-bottom: 6px; }
  .mcs { display: grid; border: 1px solid var(--line); }
  details + details { border-top: 1px solid var(--line-soft); }
  summary { display: flex; align-items: center; gap: 8px; padding: 9px 10px; list-style: none; }
  summary::-webkit-details-marker { display: none; }
  summary:hover { background: var(--ink-3); }
  summary :global(svg) { transition: transform var(--dur) var(--ease); color: var(--paper-dim); }
  details[open] > summary :global(svg) { transform: rotate(90deg); }
  summary .hint { margin-left: auto; font-size: var(--fs-xs); }
  details .vers { padding: 0 10px 4px 32px; }
  .vers { list-style: none; margin: 0; padding: 0; display: grid; }
  .vers li { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 10px; align-items: center; padding: 8px 0; border-bottom: 1px solid var(--line-soft); }
  .vm { min-width: 0; }
  .vm .hint { font-size: 12px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .tag { font-size: 11.5px; padding: 1px 6px; background: var(--ink-4); color: var(--paper-dim); margin-left: 6px; }
  .tag.beta, .tag.alpha { background: rgba(255, 173, 50, 0.16); color: var(--mango); }
</style>
