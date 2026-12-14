<script lang="ts">
  import { fade } from 'svelte/transition';
  // One content tab (Mods, Shaders, Resource packs, Data packs): the same component, parameterized by `type`. The instance's content list
  // and the update infos are loaded once by ProfilePage (they also feed the tab counts) and passed in.
  import { untrack } from 'svelte';
  import MagnifyingGlassIcon from 'phosphor-svelte/lib/MagnifyingGlassIcon';
  import FolderOpenIcon from 'phosphor-svelte/lib/FolderOpenIcon';
  import TrashIcon from 'phosphor-svelte/lib/TrashIcon';
  import ArrowCircleUpIcon from 'phosphor-svelte/lib/ArrowCircleUpIcon';
  import MonitorIcon from 'phosphor-svelte/lib/MonitorIcon';
  import PuzzlePieceIcon from 'phosphor-svelte/lib/PuzzlePieceIcon';
  import TagIcon from 'phosphor-svelte/lib/TagIcon';
  import DevicesIcon from 'phosphor-svelte/lib/DevicesIcon';
  import LightningIcon from 'phosphor-svelte/lib/LightningIcon';
  import ArrowsLeftRightIcon from 'phosphor-svelte/lib/ArrowsLeftRightIcon';
  import VersionSwitch from './VersionSwitch.svelte';
  import Lazy from '../Lazy.svelte';
  import { dialogs } from '../../lib/lazy';
  import HardDrivesIcon from 'phosphor-svelte/lib/HardDrivesIcon';
  import PlusIcon from 'phosphor-svelte/lib/PlusIcon';
  import Tile from '../Tile.svelte';
  import Toggle from '../Toggle.svelte';
  import Check from '../Check.svelte';
  import PowerIcon from 'phosphor-svelte/lib/PowerIcon';
  import ProhibitIcon from 'phosphor-svelte/lib/ProhibitIcon';
  import XIcon from 'phosphor-svelte/lib/XIcon';
  import ArrowsClockwiseIcon from 'phosphor-svelte/lib/ArrowsClockwiseIcon';
  import SortAscendingIcon from 'phosphor-svelte/lib/SortAscendingIcon';
  import SortDescendingIcon from 'phosphor-svelte/lib/SortDescendingIcon';
  import ClockIcon from 'phosphor-svelte/lib/ClockIcon';
  import ClockCounterClockwiseIcon from 'phosphor-svelte/lib/ClockCounterClockwiseIcon';
  import CaretDownIcon from 'phosphor-svelte/lib/CaretDownIcon';
  import { cm, openMenuFor, type MenuItem } from '../../lib/contextMenu.svelte';
  import VirtualList from '../VirtualList.svelte';
  import ConfirmDialog from '../ConfirmDialog.svelte';
  import EmptyState from '../EmptyState.svelte';
  import LoadError from '../LoadError.svelte';
  import ListRowSkeleton from '../skeleton/ListRowSkeleton.svelte';
  import { contextmenu } from '../../lib/contextMenu.svelte';
  import { contentMenu } from '../../lib/menus';
  import { tip } from '../../lib/tooltip';
  import { sideIcons, sideOf } from '../../lib/sides';
  import type { Key } from '../../lib/i18n';
  import type { LoadState } from '../../lib/loadState.svelte';
  import { app, errorText, getApi, installs, nav, openDiscover, startInstall, startUpdates, t, toast, tp } from '../../lib/stores.svelte';
  import type { ContentItem, ContentMeta, ContentType, ProfileView, ProjectHit, UpdateInfo } from '../../lib/types';

  interface Props {
    profile: ProfileView;
    type: ContentType;
    /** Everything installed in the instance (all types); `null` until the first answer. */
    items: ContentItem[] | null;
    infos: UpdateInfo[];
    /** Author and client / server side by project id (arrives a moment after the list; local files have none). */
    meta?: Record<string, ContentMeta>;
    load: Pick<LoadState<ContentItem[]>, 'phase' | 'error' | 'showSkeleton' | 'retry'>;
    onitems: (items: ContentItem[]) => void;
    /** Re-reads the instance folder (files the user added by hand) and checks for updates. */
    onrefresh?: () => void;
    refreshing?: boolean;
  }
  let { profile, type, items, infos, meta = {}, load, onitems, onrefresh, refreshing = false }: Props = $props();

  // A link from the crash panel opens the Mods tab already searching for that mod; the request is used once.
  let query = $state(untrack(() => (type === 'mod' ? nav.contentQuery : null) ?? ''));
  $effect(() => { if (type === 'mod' && nav.contentQuery !== null) { query = nav.contentQuery; nav.contentQuery = null; } });
  let pending = $state<Record<string, boolean>>({});
  let confirmItem = $state<ContentItem | null>(null);
  let switching = $state<ContentItem | null>(null);
  // An update that reached 100 % keeps showing "100%" until the list has the new version (the progress entry is gone a moment before the
  // reloaded list arrives); then the version changes in one step instead of flashing the old "update to" label in between.
  let finishing = $state<Record<string, boolean>>({});
  let seenInstalls: string[] = [];
  $effect(() => {
    const now = Object.keys(installs);
    for (const id of seenInstalls) if (!now.includes(id) && mine.find((i) => i.projectId === id)?.updateAvailable) { finishing[id] = true; setTimeout(() => { delete finishing[id]; }, 15_000); }
    seenInstalls = now;
  });
  $effect(() => { for (const id of Object.keys(finishing)) if (!mine.find((i) => i.projectId === id)?.updateAvailable) delete finishing[id]; });
  // the project window (description / versions) over the list: the name opens the description, the version the versions of this instance
  let drawer = $state<{ item: ContentItem; tab: 'about' | 'versions' } | null>(null);
  let author = $state<string | null>(null);
  const hitOf = (it: ContentItem): ProjectHit => ({
    projectId: it.projectId, slug: it.slug ?? it.projectId, title: it.title, author: meta[it.projectId]?.author ?? '', description: '',
    type: it.type as ProjectHit['type'], iconUrl: it.iconUrl, downloads: 0, follows: 0, categories: [], gameVersions: [], loaders: [], dateModified: '',
    installedIn: [profile.id], clientSide: meta[it.projectId]?.clientSide ?? null, serverSide: meta[it.projectId]?.serverSide ?? null,
  });
  function installFromDrawer(it: ContentItem, versionId?: string) {
    drawer = null;
    if (!versionId) { if (it.updateAvailable) update(it); return; }
    startUpdates(profile.id, [{ projectId: it.projectId, title: it.title, versionId }]);
  }
  // The rows are narrower than the header by the width of the list's scrollbar (when there is one): the header gets the same space, so
  // labels and cells stay on the same lines.
  let listEl: HTMLDivElement | undefined = $state();
  $effect(() => {
    void shown.length;
    const vl = listEl?.querySelector<HTMLElement>('.vl');
    if (!listEl || !vl) return;
    const root = listEl;
    const set = () => root.style.setProperty('--sb', `${vl.offsetWidth - vl.clientWidth}px`);
    set();
    if (typeof ResizeObserver === 'undefined') return;
    const ro = new ResizeObserver(set);
    ro.observe(vl);
    return () => ro.disconnect();
  });
  let blocked = $state<{ item: ContentItem; dependents: string[] } | null>(null);
  let confirmOff = $state<ContentItem | null>(null);
  // ---- selection and bulk actions ----
  let sel = $state<Record<string, boolean>>({});
  let confirmBulk = $state(false);
  /** Moves the node to <body> while it exists. */
  function portal(node: HTMLElement) { document.body.appendChild(node); return { destroy() { node.remove(); } }; }
  let bulkBusy = $state(false);
  let working = $state(false);

  const title = (id: string) => items?.find((i) => i.projectId === id)?.title ?? id;
  /** Where an item can be used (lib/sides.ts); null for local files and when Modrinth does not say. */
  const sides = (id: string) => sideOf(meta[id]?.clientSide, meta[id]?.serverSide);
  const showEnv = $derived(type === 'mod');
  const mine = $derived((items ?? []).filter((i) => i.type === type));
  type SortKey = 'az' | 'za' | 'new' | 'old';
  let sortKey = $state<SortKey>('az');
  /** Newest / oldest by install time; files without a time (added by hand before it was recorded) go last either way. */
  const bySort = (a: ContentItem, b: ContentItem): number => {
    if (sortKey === 'az') return a.title.localeCompare(b.title);
    if (sortKey === 'za') return b.title.localeCompare(a.title);
    const x = a.installedAt, y = b.installedAt;
    if (x == null || y == null) return x == null && y == null ? a.title.localeCompare(b.title) : x == null ? 1 : -1;
    return (sortKey === 'new' ? y - x : x - y) || a.title.localeCompare(b.title);
  };
  const SORTS: { key: SortKey; icon: MenuItem['icon'] }[] = [
    { key: 'az', icon: SortAscendingIcon }, { key: 'za', icon: SortDescendingIcon }, { key: 'new', icon: ClockIcon }, { key: 'old', icon: ClockCounterClockwiseIcon },
  ];
  const sortCur = $derived(SORTS.find((x) => x.key === sortKey) ?? SORTS[0]);
  const sortLabel = (k: SortKey) => t(`content.sort.${k}` as Key);
  const sortMenu = (): MenuItem[] => SORTS.map((x) => ({ id: x.key, label: sortLabel(x.key), icon: x.icon, run: () => (sortKey = x.key) }));
  const shown = $derived.by(() => {
    const q = query.trim().toLowerCase();
    return mine.filter((i) => !q || i.title.toLowerCase().includes(q) || i.filename.toLowerCase().includes(q)).sort(bySort);
  });
  const myInfos = $derived(infos.filter((u) => u.type === type));
  const updatable = $derived(mine.filter((i) => i.updateAvailable));
  const picked = $derived(mine.filter((i) => sel[i.projectId]));
  const allOn = $derived(shown.length > 0 && shown.every((i) => sel[i.projectId]));
  const someOn = $derived(picked.length > 0 && !allOn);
  const pickedInfos = $derived(myInfos.filter((u) => sel[u.projectId]));
  // what is gone from the list (uninstalled, other tab) leaves the selection
  $effect(() => {
    const ids = new Set(mine.map((i) => i.projectId));
    for (const id of untrack(() => Object.keys(sel))) if (!ids.has(id)) delete sel[id];
  });
  function pickAll(on: boolean) { for (const i of shown) { if (on) sel[i.projectId] = true; else delete sel[i.projectId]; } }
  function pick(id: string, on: boolean) { if (on) sel[id] = true; else delete sel[id]; }
  const clearSel = () => { for (const id of Object.keys(sel)) delete sel[id]; };
  async function bulkToggle(enabled: boolean) {
    const todo = picked.filter((i) => i.enabled !== enabled);
    if (!todo.length) return;
    bulkBusy = true;
    let last: ContentItem[] | null = null;
    let n = 0;
    for (const it of todo) {
      try { last = (await getApi().contentToggle({ profileId: profile.id, projectId: it.projectId, enabled })).items; n++; }
      catch (e) { toast(errorText(e), 'error'); break; }
    }
    if (last) onitems(last);
    if (n) toast(t(enabled ? 'content.bulk.enabled' : 'content.bulk.disabled', { n }), 'ok');
    bulkBusy = false;
  }
  /** Removes the selection. Something other content still needs is refused by the backend: it is retried after the others (they may be the ones that needed it) and kept when it stays blocked. */
  async function bulkDelete() {
    bulkBusy = true;
    let rest = [...picked];
    let last: ContentItem[] | null = null;
    let removed = 0;
    let progress = true;
    let failed = false;
    while (rest.length && progress && !failed) {
      progress = false;
      const next: ContentItem[] = [];
      for (const it of rest) {
        try {
          const r = await getApi().contentUninstall({ profileId: profile.id, projectId: it.projectId });
          if (r.blocked) next.push(it); else { last = r.items; removed++; progress = true; delete sel[it.projectId]; }
        } catch (e) { toast(errorText(e), 'error'); failed = true; break; }
      }
      rest = next;
    }
    if (last) onitems(last);
    confirmBulk = false;
    if (removed) toast(t('content.bulk.deleted', { n: removed }), 'ok');
    if (rest.length && !failed) toast(t('content.bulk.skipped', { n: rest.length }), 'info');
    bulkBusy = false;
  }
  function bulkUpdate() { startUpdates(profile.id, pickedInfos.map((u) => ({ projectId: u.projectId, title: u.title, versionId: u.versionId }))); }

  async function toggle(it: ContentItem, enabled: boolean) {
    pending[it.projectId] = true;
    try {
      const r = await getApi().contentToggle({ profileId: profile.id, projectId: it.projectId, enabled });
      onitems(r.items);
      if (r.affected.length) toast(t(enabled ? 'content.alsoEnabled' : 'content.alsoDisabled', { list: r.affected.map(title).join(', ') }), 'info');
    } catch (e) { toast(errorText(e), 'error'); }
    delete pending[it.projectId];
  }
  async function uninstall(it: ContentItem) {
    working = true;
    try {
      const r = await getApi().contentUninstall({ profileId: profile.id, projectId: it.projectId });
      confirmItem = null;
      if (r.blocked) blocked = { item: it, dependents: r.dependents };
      else { onitems(r.items); toast(t('content.uninstalled', { name: it.title }), 'ok'); }
    } catch (e) { toast(errorText(e), 'error'); confirmItem = null; }
    working = false;
  }
  /** A single item goes at once (no confirmation); something other content still needs is refused by the backend and explained. Only removing
   *  several selected items asks first. */
  function askUninstall(it: ContentItem) { void uninstall(it); }
  /** Single update: straight to the dependency dialog for this instance (picker skipped), showing what the new version needs. */
  /** Updates start right away in the background (all at the same time); each button counts up to 100 % and then shows the new version. */
  function update(it: ContentItem) {
    const info = infos.find((u) => u.projectId === it.projectId);
    startUpdates(profile.id, [{ projectId: it.projectId, title: it.title, versionId: info?.versionId }]);
  }
  function updateAll() { startUpdates(profile.id, myInfos.map((u) => ({ projectId: u.projectId, title: u.title, versionId: u.versionId }))); }
  /** Disabling something other content needs cascades; say so before it happens. */
  function askToggle(it: ContentItem, enabled: boolean) {
    const live = it.requiredBy.filter((id) => items?.find((i) => i.projectId === id)?.enabled);
    if (!enabled && live.length) confirmOff = it; else toggle(it, enabled);
  }
  async function openFolder() {
    try { toast(await getApi().contentOpenFolder({ profileId: profile.id, type }), 'info'); } catch (e) { toast(errorText(e), 'error'); }
  }
  const add = () => openDiscover(profile.id, type);
  const k = (base: string) => `${base}.${type}` as Key;
</script>

<div class="ct">
  <!-- nothing installed: no search, no folder button, no toolbar. The empty state below carries the one action that makes sense. -->
  {#if items === null || mine.length > 0}
  <div class="bar">
    <label class="search">
      <MagnifyingGlassIcon weight="bold" size={16} aria-hidden="true" />
      <span class="sr-only">{t(k('content.search'))}</span>
      <input class="field" type="search" data-search placeholder={t(k('content.search'))} bind:value={query} />
    </label>
    <button class="btn" type="button" aria-haspopup="menu" aria-expanded={cm.open && cm.anchor?.dataset.menuFor === 'sort'} data-menu-for="sort" aria-label={t('library.sort')}
      onclick={(e) => openMenuFor(e.currentTarget, sortMenu(), t('library.sort'))}>
      {#if sortCur.icon}{@const Ic = sortCur.icon}<Ic weight="bold" size={16} aria-hidden="true" />{/if}{sortLabel(sortKey)}<CaretDownIcon class="caret" weight="bold" size={12} aria-hidden="true" />
    </button>
    {#if onrefresh}<button class="btn" type="button" disabled={refreshing} title={t('content.refresh')} onclick={onrefresh}><span class="ic-spin" class:spin={refreshing}><ArrowsClockwiseIcon weight="bold" size={16} aria-hidden="true" /></span>{t('content.reload')}</button>{/if}
    <button class="btn" type="button" onclick={openFolder}><FolderOpenIcon weight="bold" size={16} aria-hidden="true" />{t('content.openFolder')}</button>
    <button class="btn accent" type="button" onclick={add}><PlusIcon weight="bold" size={16} aria-hidden="true" />{t(k('content.add'))}</button>
  </div>
  {/if}

  {#if updatable.length}
    <div class="note" role="status">
      <ArrowCircleUpIcon weight="bold" size={16} aria-hidden="true" />
      <span>{tp(`content.updatesAvailable.${type}`, updatable.length)}</span>
      <button class="btn" type="button" disabled={!myInfos.length} onclick={updateAll}>{t('content.updateAll')}</button>
    </div>
  {/if}

  {#if items === null}
    {#if load.phase === 'error'}<LoadError error={load.error} onretry={() => load.retry()} />
    {:else if load.showSkeleton}<div class="list"><ListRowSkeleton count={8} rowHeight={62} img={40} tail={34} /></div>{/if}
  {:else if mine.length === 0}
    <EmptyState title={t(k('content.emptyTitle'))} hint={t(k('content.empty'))}>
      <button class="btn accent" type="button" onclick={add}><PlusIcon weight="bold" size={16} aria-hidden="true" />{t(k('content.add'))}</button>
      <button class="btn" type="button" onclick={openFolder}><FolderOpenIcon weight="bold" size={16} aria-hidden="true" />{t('content.openFolder')}</button>
    </EmptyState>
  {:else if shown.length === 0}
    <EmptyState title={t('content.noMatch')} hint={t('library.emptyHint')}>
      <button class="btn" type="button" onclick={() => (query = '')}>{t('library.clearSearch')}</button>
    </EmptyState>
  {:else}
    <div class="list" style:--rows={shown.length} class:has-env={showEnv} bind:this={listEl}>
      <div class="th">
        <span class="cbx"><Check checked={allOn} indeterminate={someOn} label={t('content.sel.all')} onchange={pickAll} /></span>
        <span></span>
        <span><PuzzlePieceIcon weight="bold" size={14} />{t('content.col.project')}</span>
        <span class="c"><TagIcon weight="bold" size={14} />{t('col.version')}</span>
        {#if showEnv}<span class="c"><DevicesIcon weight="bold" size={14} />{t('content.col.env')}</span>{/if}
        <span class="c"><LightningIcon weight="bold" size={14} />{t('content.col.actions')}</span>
      </div>
      <VirtualList separators items={shown} rowHeight={62} key={(i) => i.projectId} label={t(`content.type.${type}` as Key)}>
        {#snippet row(it)}
          {@const inst = installs[it.projectId]}
          <div class="item" class:off={!it.enabled} class:picked={sel[it.projectId]} use:contextmenu={() => contentMenu(it, { toggle: (x, on) => askToggle(x, on), update: (x) => update(x), remove: (x) => askUninstall(x) })}>
            <span class="cbx"><Check checked={!!sel[it.projectId]} label={t('content.sel.row', { name: it.title })} onchange={(on) => pick(it.projectId, on)} /></span>
            <Tile kind="mod" id={it.projectId} src={it.iconUrl} size={40} radius={6} />
            <div class="main">
              <div class="l1">
                {#if it.local}<b class="nm" title={it.title}>{it.title}</b>
                {:else}<button class="nm link" type="button" title={it.title} onclick={() => (drawer = { item: it, tab: 'about' })}>{it.title}</button>{/if}
                {#if it.local}<span class="tag">{t('content.local')}</span>{/if}
              </div>
              <div class="l2">{#if meta[it.projectId]?.author}<button class="au" type="button" aria-label={t('author.show', { author: meta[it.projectId].author })} onclick={() => (author = meta[it.projectId].author)}>{meta[it.projectId].author}</button>{/if}</div>
            </div>
            <div class="vcell">
              <span class="v1">
                {#if it.local}<span class="ver mono" title={it.versionNumber ?? ''}>{it.versionNumber ?? '?'}</span>
                {:else}{#key it.versionNumber}<button class="ver mono link" type="button" title={it.versionNumber ?? ''} in:fade={{ duration: 200 }} onclick={() => (drawer = { item: it, tab: 'versions' })}>{it.versionNumber ?? '?'}</button>{/key}{/if}
                {#if it.updateAvailable}
                {@const busyUpd = !!inst || !!finishing[it.projectId]}
                <button class="btn upd" class:run={busyUpd} type="button" disabled={busyUpd || it.local} onclick={() => update(it)} aria-label={t('content.updateTo', { name: it.title, v: it.updateAvailable })}>
                  {#if busyUpd}<span class="mono">{inst ? Math.round((inst.done / inst.total) * 100) : 100}%</span>
                  {:else}<ArrowCircleUpIcon weight="bold" size={14} aria-hidden="true" />{it.updateAvailable}{/if}
                </button>
                {/if}
              </span>
              <span class="fn mono" title={it.filename}>{it.filename}</span>
            </div>
            {#if showEnv}
              {@const sd = sides(it.projectId)}
              <div class="env" role="group" aria-label={t('content.col.env')}>
                {#if sd}
                  {@const hint = t(`discover.side.${sd}Hint` as Key)}
                  <span class="ei" role="img" use:tip={hint} aria-label={hint}>
                    {#if sideIcons(sd).client}<MonitorIcon weight="bold" size={18} />{/if}{#if sideIcons(sd).server}<HardDrivesIcon weight="bold" size={18} />{/if}
                  </span>
                {:else}<span class="dash" aria-hidden="true">–</span>{/if}
              </div>
            {/if}
            <div class="acts">
            <button class="btn ghost ic" type="button" disabled={!!inst || it.local || !it.projectId} aria-label="{t('content.switch.btn')}: {it.title}" use:tip={t('content.switch.btn')} onclick={() => (switching = it)}><ArrowsLeftRightIcon weight="bold" size={16} aria-hidden="true" /></button>
            <Toggle checked={it.enabled} disabled={pending[it.projectId]} label="{t('content.enabled')}: {it.title}"
              onchange={(on, e) => { if (!on && it.requiredBy.length) e.currentTarget.checked = true; askToggle(it, on); }} />
            <button class="btn ghost ic" type="button" aria-label="{t('content.uninstall')}: {it.title}" title={t('content.uninstall')} onclick={() => askUninstall(it)}><TrashIcon weight="bold" size={16} aria-hidden="true" /></button>
            </div>
          </div>
        {/snippet}
      </VirtualList>
    </div>
  {/if}
</div>

{#if drawer}
  {@const d = drawer}
  <Lazy load={dialogs.projectDrawer} props={{ hit: hitOf(d.item), scope: profile, installed: items?.find((i) => i.projectId === d.item.projectId) ?? d.item, tab: d.tab,
    busy: !!installs[d.item.projectId], progress: installs[d.item.projectId] ? Math.round((installs[d.item.projectId].done / installs[d.item.projectId].total) * 100) : 0,
    oninstall: (vid?: string) => installFromDrawer(d.item, vid), onclose: () => (drawer = null), onauthor: (a: string) => { drawer = null; author = a; } }} />
{/if}
{#if author}
  <!-- a project from the creator's profile opens in Discover, for this instance -->
  <Lazy load={dialogs.authorDrawer} props={{ source: 'modrinth', name: author, onclose: () => (author = null),
    onopen: (h: ProjectHit) => { author = null; nav.discoverHit = h; openDiscover(profile.id, h.type === 'modpack' ? 'mod' : h.type); } }} />
{/if}
{#if switching}
  <VersionSwitch {profile} item={switching} onclose={() => (switching = null)} />
{/if}
<!-- the bulk actions float over everything (moved to <body>, so no clipping or transform of the page can touch it) -->
{#if picked.length}
  <div class="bulk" role="toolbar" aria-label={t('content.sel.n', { n: picked.length })} use:portal>
    <span class="bn">{t('content.sel.n', { n: picked.length })}</span>
    <button class="bi" type="button" use:tip={t('content.sel.clear')} aria-label={t('content.sel.clear')} disabled={bulkBusy} onclick={clearSel}><XIcon weight="bold" size={16} aria-hidden="true" /></button>
    <span class="sep" aria-hidden="true"></span>
    {#if pickedInfos.length}<button class="bi" type="button" use:tip={`${t('content.bulk.update')} (${pickedInfos.length})`} aria-label={t('content.bulk.update')} disabled={bulkBusy} onclick={bulkUpdate}><ArrowCircleUpIcon weight="bold" size={18} aria-hidden="true" /></button>{/if}
    <button class="bi" type="button" use:tip={t('content.bulk.enable')} aria-label={t('content.bulk.enable')} disabled={bulkBusy} onclick={() => bulkToggle(true)}><PowerIcon weight="bold" size={18} aria-hidden="true" /></button>
    <button class="bi" type="button" use:tip={t('content.bulk.disable')} aria-label={t('content.bulk.disable')} disabled={bulkBusy} onclick={() => bulkToggle(false)}><ProhibitIcon weight="bold" size={18} aria-hidden="true" /></button>
    <span class="sep" aria-hidden="true"></span>
    <button class="bi del" type="button" use:tip={t('content.bulk.delete')} aria-label={t('content.bulk.delete')} disabled={bulkBusy} onclick={() => (confirmBulk = true)}><TrashIcon weight="bold" size={18} aria-hidden="true" /></button>
  </div>
{/if}

{#if confirmItem}
  <ConfirmDialog title={t('content.uninstallTitle', { name: confirmItem.title })} body={t('content.uninstallBody', { file: confirmItem.filename })} facts={[{ label: t('col.version'), value: confirmItem.versionNumber ?? '?' }, ...(confirmItem.local ? [{ label: t('content.source'), value: t('content.local') }] : [])]} warn={confirmItem.dependency ? t('content.uninstallDepWarn') : ''} note={app.config?.autoSnapshot ? t('flow.snapshotFirst') : ''} confirmLabel={t('content.uninstall')} danger busy={working}
    onconfirm={() => confirmItem && uninstall(confirmItem)} oncancel={() => (confirmItem = null)} />
{/if}
{#if confirmBulk}
  <ConfirmDialog title={t('content.bulk.deleteTitle', { n: picked.length })} body={t('content.bulk.deleteBody')} items={picked.map((i) => i.title)} note={app.config?.autoSnapshot ? t('flow.snapshotFirst') : ''} confirmLabel={t('content.bulk.delete')} danger busy={bulkBusy}
    onconfirm={bulkDelete} oncancel={() => (confirmBulk = false)} />
{/if}
{#if confirmOff}
  <ConfirmDialog title={t('content.disableTitle', { name: confirmOff.title })} body={t('content.disableBody')} items={confirmOff.requiredBy.map(title)} confirmLabel={t('content.disable')}
    onconfirm={() => { const it = confirmOff; confirmOff = null; if (it) toggle(it, false); }} oncancel={() => (confirmOff = null)} />
{/if}
{#if blocked}
  <ConfirmDialog infoOnly title={t('content.blockedTitle', { name: blocked.item.title })} body={t('content.blockedBody')} items={blocked.dependents.map(title)} confirmLabel="" onconfirm={() => {}} oncancel={() => (blocked = null)} />
{/if}

<style>
  .ct { flex: 1 1 0; display: flex; flex-direction: column; gap: 10px; min-height: 320px; }
  .bar { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }
  .search { position: relative; flex: 1; min-width: 160px; }
  .search :global(svg) { position: absolute; left: 12px; top: 10px; color: var(--paper-mute); pointer-events: none; }
  .search .field { width: 100%; padding-left: 36px; }
  .note { display: flex; align-items: center; gap: 10px; padding: 6px 8px 6px 14px; background: rgba(255, 173, 50, 0.08); border: 1px solid rgba(255, 173, 50, 0.3); color: var(--mango); }
  .note span { flex: 1; color: var(--paper); }
  /* the list fills the rest of the window and scrolls inside (virtualised); the page around it does not scroll */
  /* a short list ends right after its last row; a long one is cut at the window bottom and scrolls inside */
  .list { flex: 0 1 auto; display: flex; flex-direction: column; align-items: stretch; border: 1px solid var(--line); overflow: hidden; min-height: 0; background: var(--ink-1); }
  .list[style*='--rows'] { height: calc(var(--rows) * 62px + 38px); }
  /* the table: icon | project | version | env (mods) | actions; the header row uses the same columns */
  .th, .item { display: grid; grid-template-columns: 22px 40px minmax(0, 1.1fr) minmax(0, 1.5fr) 128px; gap: 12px; align-items: center; padding: 0 10px 0 12px; }
  .th { padding-right: calc(10px + var(--sb, 0px)); }
  .list.has-env .th, .list.has-env .item { grid-template-columns: 22px 40px minmax(0, 1.1fr) minmax(0, 1.5fr) 122px 128px; }
  .th { flex: none; height: 36px; border-bottom: 1px solid var(--line); background: var(--pane-2); font-size: var(--fs-xs); letter-spacing: 0.08em; text-transform: uppercase; color: var(--paper-mute); font-weight: 600; }
  .th span { display: inline-flex; align-items: center; gap: 6px; min-width: 0; }
  .item { height: 100%; }
  .item.picked { background: color-mix(in srgb, var(--accent-fill) 9%, transparent); }
  /* the same turning arrows as the servers' Refresh button */
  .ic-spin { display: inline-flex; }
  .spin { animation: spin 1s linear infinite; }
  @keyframes spin { to { transform: rotate(360deg); } }
  .cbx { display: grid; place-items: center; }
  /* floating action bar: bottom centre of the window, above every view */
  .bulk { position: fixed; left: 50%; bottom: 24px; transform: translateX(-50%); z-index: 80; display: flex; align-items: center; gap: 6px; padding: 8px 10px 8px 16px; background: var(--solid-2); border: 1px solid var(--line); box-shadow: var(--shadow-float); animation: pop-in var(--dur) var(--ease); }
  .bn { font-weight: 600; white-space: nowrap; padding-right: 4px; }
  .bi { width: 34px; height: 34px; display: grid; place-items: center; color: var(--paper-dim); }
  .bi:hover:not(:disabled) { background: var(--ink-4); color: var(--paper); }
  .bi.del { color: var(--tomato); }
  .bi.del:hover:not(:disabled) { background: color-mix(in srgb, var(--tomato) 18%, transparent); color: var(--tomato); }
  .bi:disabled { opacity: 0.45; }
  .sep { width: 1px; height: 22px; background: var(--line); margin: 0 4px; }
  /* alignment lines: every column's content starts exactly where its label starts (label, project name, version, env icons, first action) */
  .vcell { min-width: 0; display: grid; gap: 3px; justify-items: start; text-align: left; }
  /* long file names are cut with an ellipsis inside the column, never run under the next one */
  .vcell > * { max-width: 100%; }
  .v1 { display: flex; align-items: center; gap: 8px; min-width: 0; max-width: 100%; }
  .env { display: flex; align-items: center; justify-content: flex-start; gap: 8px; color: var(--paper-dim); }
  .ei { display: inline-flex; gap: 8px; }
  .dash { color: var(--paper-mute); }
  /* fixed slots (change version | on-off | delete); an available update is shown next to the version number */
  .acts { display: grid; grid-template-columns: 34px 44px 34px; align-items: center; justify-content: start; gap: 8px; margin-left: -9px; /* the glyph, not the 34px button box, starts at the label */ }
  .link { text-align: left; padding: 0; max-width: 100%; }
  .link:hover { color: var(--mango); text-decoration: underline; text-decoration-thickness: 2px; text-underline-offset: 3px; }
  .au { color: var(--paper-mute); font-size: 12.5px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 100%; text-align: left; transition: color var(--dur) var(--ease); }
  .au:hover { color: var(--mango); text-decoration: underline; text-underline-offset: 2px; }
  .item:hover { background: var(--ink-2); }
  .item.off .nm, .item.off .ver { opacity: 0.5; }
  .main { min-width: 0; display: grid; gap: 3px; }
  .l1 { display: flex; align-items: center; gap: 8px; min-width: 0; }
  .nm { font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .ver { font-size: 13px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .tag { font-size: 11.5px; padding: 1px 6px; background: var(--ink-4); color: var(--paper-dim); white-space: nowrap; }
  .l2 { display: flex; align-items: center; gap: 6px; min-width: 0; color: var(--paper-mute); font-size: 12.5px; overflow: hidden; }
  .fn { color: var(--paper-mute); font-size: 12.5px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .upd.run { min-width: 54px; justify-content: center; opacity: 1; }
  .upd { height: 24px; padding: 0 8px; border-color: var(--mango); color: var(--mango); font-size: 13px; }
  .ic { width: 34px; height: 34px; padding: 0; justify-content: center; }
  .ic:hover:not(:disabled) { color: var(--tomato); }
</style>
