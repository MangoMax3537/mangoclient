<script lang="ts">
  import { onMount } from 'svelte';
  import LoadError from './LoadError.svelte';
  import Skeleton from './skeleton/Skeleton.svelte';
  import { BusyGate, createLoadState } from '../lib/loadState.svelte';
  import XIcon from 'phosphor-svelte/lib/XIcon';
  import UploadSimpleIcon from 'phosphor-svelte/lib/UploadSimpleIcon';
  import ShuffleIcon from 'phosphor-svelte/lib/ShuffleIcon';
  import PlusIcon from 'phosphor-svelte/lib/PlusIcon';
  import Check from './Check.svelte';
  import LoaderIcon from './LoaderIcon.svelte';
  import { pickImage } from '../lib/pickImage';
  import CheckIcon from 'phosphor-svelte/lib/CheckIcon';
  import PaletteIcon from 'phosphor-svelte/lib/PaletteIcon';
  import BlockIcon from './BlockIcon.svelte';
  import Tile from './Tile.svelte';
  import IconPicker from './IconPicker.svelte';
  import { BRAND_ICON_ID, ICON_COLORS, blockForSeed, choiceFromIcon, findBlock, iconTint, type IconChoice } from '../lib/instanceIcon';
  import { actions, app, blocks, errorText, getApi, nav, startInstall, t } from '../lib/stores.svelte';
  import type { Loader, LoaderVersion, VersionManifest } from '../lib/types';
  import MenuSelect from './MenuSelect.svelte';
  import TagIcon from 'phosphor-svelte/lib/TagIcon';

  const LOADERS: Loader[] = ['vanilla', 'fabric', 'neoforge', 'forge', 'quilt'];

  let dlg: HTMLDialogElement | undefined = $state();
  const prefill = nav.newProfilePrefill;
  let name = $state(prefill?.name ?? '');
  // an accent colour of its own for every new instance (changeable on its page)
  let color = $state<string>(ICON_COLORS[Math.floor(Math.random() * ICON_COLORS.length)]);
  let manifest = $state<VersionManifest | null>(null);
  const manifestLoad = createLoadState<VersionManifest>({ isEmpty: () => false });
  const lvGate = new BusyGate();
  $effect(() => { lvGate.update(loaderLoading); return () => lvGate.destroy(); });
  let snapshots = $state(false);
  let mcVersion = $state('');
  let loader = $state<Loader>(prefill?.loader ?? 'vanilla');
  let loaderVersions = $state<LoaderVersion[]>([]);
  /** Loader version: the recommended (stable) build, the newest one, or one picked from the list. */
  let lvMode = $state<'stable' | 'latest' | 'other'>('stable');
  let otherVersion = $state('');
  const loaderVersion = $derived(lvMode === 'stable' ? ((loaderVersions.find((x) => x.stable) ?? loaderVersions[0])?.version ?? '')
    : lvMode === 'latest' ? (loaderVersions[0]?.version ?? '') : (otherVersion || ((loaderVersions.find((x) => x.stable) ?? loaderVersions[0])?.version ?? '')));
  let loaderLoading = $state(false);
  let creating = $state(false);
  // icon: auto previews a block from a per-dialog seed; on create it is saved as that explicit block so what you saw is what you get
  const seed = crypto.randomUUID?.() ?? String(Math.random());
  let iconChoice = $state<IconChoice>(choiceFromIcon(null));
  let pickIcon = $state(false);
  const iconTone = $derived(iconTint({ color, loader }));
  const iconBlock = $derived.by(() => {
    if (blocks.status?.state !== 'ready') return null;
    return iconChoice.kind === 'block' ? findBlock(blocks.status, iconChoice.block) : iconChoice.kind === 'auto' ? blockForSeed(seed, blocks.status.blocks) : null;
  });
  let error = $state('');

  const versionOptions = $derived((manifest?.versions ?? []).filter((v) => snapshots || v.type === 'release' || v.id === mcVersion));
  const loaderName = (l: Loader) => (l === 'vanilla' ? t('profile.vanilla') : l === 'neoforge' ? 'NeoForge' : l[0].toUpperCase() + l.slice(1));
  /** Without a name of its own the instance is called after loader and version, numbered when that name exists: "Fabric 26.4 (1)". */
  const autoName = $derived.by(() => {
    const base = `${loaderName(loader)} ${mcVersion}`.trim();
    const taken = new Set(app.profiles.map((p) => p.name));
    if (!taken.has(base)) return base;
    let n = 1;
    while (taken.has(`${base} (${n})`)) n++;
    return `${base} (${n})`;
  });
  const canCreate = $derived(!creating && !!mcVersion && (loader === 'vanilla' || (!loaderLoading && !!loaderVersion)));
  async function uploadIcon() {
    const p = await pickImage(t('icons.tab.upload')).catch(() => null);
    if (p) iconChoice = { kind: 'image', path: p.path, name: p.name, preview: p.preview };
  }
  function randomIcon() {
    const list = blocks.status?.state === 'ready' ? blocks.status.blocks : [];
    if (list.length) iconChoice = { kind: 'block', block: list[Math.floor(Math.random() * list.length)].id };
    // a new colour too, never the same one twice in a row
    const others = ICON_COLORS.filter((c) => c !== color);
    color = others[Math.floor(Math.random() * others.length)];
  }

  onMount(() => {
    dlg?.showModal();
    manifestLoad.run(() => getApi().versionsManifest());
    return () => manifestLoad.cancel();
  });

  $effect(() => {
    const m = manifestLoad.data;
    if (m && !manifest) {
      manifest = m;
      mcVersion = prefill?.mcVersion && m.versions.some((v) => v.id === prefill.mcVersion) ? prefill.mcVersion : m.latest.release;
    }
  });

  function close() { nav.newProfile = false; nav.newProfilePrefill = null; }

  let loadSeq = 0;
  async function loadLoader() {
    const seq = ++loadSeq;
    loaderVersions = []; otherVersion = '';
    if (loader === 'vanilla' || !mcVersion) return;
    loaderLoading = true;
    try {
      const l = await getApi().loaderVersions({ loader, mcVersion });
      if (seq !== loadSeq) return;
      loaderVersions = l;
    } catch (e) { if (seq === loadSeq) error = errorText(e); }
    if (seq === loadSeq) loaderLoading = false;
  }
  $effect(() => { void loader; void mcVersion; loadLoader(); });
  async function create() {
    if (!canCreate) return;
    creating = true; error = '';
    try {
      const p = await actions.createProfile(
        { name: name.trim() || autoName, mcVersion, loader, loaderVersion: loader === 'vanilla' ? null : loaderVersion },
        { color },
      );
      try {
        const b = iconChoice.kind === 'block' ? iconChoice.block : iconChoice.kind === 'auto' ? iconBlock?.id : null;
        if (iconChoice.kind === 'image') await actions.setIconImage(p.id, iconChoice.path);
        else if (b) await actions.setIconBlock(p.id, b);
      } catch { /* the instance exists; the icon can be changed on its page */ }
      close();
      // "Create new instance for this": continue with the dependency dialog for the new instance
      if (prefill?.then) startInstall({ kind: 'content', project: prefill.then, scopeProfileId: p.id });
    } catch (e) { error = errorText(e); creating = false; }
  }
</script>

<dialog bind:this={dlg} class="dlg nb" aria-labelledby="np-title" onclose={close} oncancel={close}>
  <header>
    <h2 id="np-title">{t('new.title')}</h2>
    <button class="btn ghost" type="button" aria-label={t('common.close')} onclick={close}><XIcon weight="bold" size={16} aria-hidden="true" /></button>
  </header>

  <div class="body">
    <!-- icon: the picture, and three ways to change it -->
    <div class="irow">
      <span class="ibox">
        {#if iconBlock}<BlockIcon faces={iconBlock.faces} size={96} notch={14} tint={iconTone} />
        {:else if iconChoice.kind === 'image' && iconChoice.preview}<Tile kind="profile" id={seed} src={iconChoice.preview} size={96} notch={14} />
        {:else}<Tile kind="profile" id={seed} src={null} tint={iconTone} size={96} notch={14} />{/if}
      </span>
      <div class="ibtns">
        <button class="btn" type="button" onclick={uploadIcon}><UploadSimpleIcon weight="bold" size={16} aria-hidden="true" />{t('new.upload')}</button>
        <button class="btn" type="button" disabled={blocks.status?.state !== 'ready'} onclick={randomIcon}><ShuffleIcon weight="bold" size={16} aria-hidden="true" />{t('new.randomize')}</button>
        <button class="btn" type="button" onclick={() => (pickIcon = true)}><PaletteIcon weight="bold" size={16} aria-hidden="true" />{t('new.customize')}</button>
      </div>
    </div>

    <label class="lbl" for="np-name">{t('new.name')}</label>
    <!-- svelte-ignore a11y_autofocus -->
    <input id="np-name" class="field" bind:value={name} placeholder={autoName} maxlength="48" autofocus autocomplete="off" onkeydown={(e) => e.key === 'Enter' && canCreate && create()} />

    <div class="lbl">{t('new.loader')}</div>
    <div class="chips" role="radiogroup" aria-label={t('new.loader')}>
      {#each LOADERS as l (l)}
        <button type="button" role="radio" aria-checked={loader === l} class="chip" class:on={loader === l} onclick={() => (loader = l)}>
          <LoaderIcon loader={l} size={16} />{loaderName(l)}
        </button>
      {/each}
    </div>

    <div class="lbl">{t('new.gameVersion')}</div>
    {#if manifestLoad.phase === 'error' && !manifest}
      <LoadError compact error={manifestLoad.error} onretry={() => manifestLoad.retry()} />
    {:else if !manifest}
      {#if manifestLoad.showSkeleton}<Skeleton variant="box" w="100%" h={36} radius={0} />{/if}
    {:else}
      <div class="vrow">
        <MenuSelect id="np-mc" block mono value={mcVersion} label={t('new.gameVersion')} onchange={(v) => (mcVersion = v)}
          options={versionOptions.map((v) => ({ value: v.id, label: v.id === manifest?.latest.release ? `${v.id} (${t('new.latest')})` : v.id, icon: TagIcon }))} />
        <label class="snap"><Check checked={snapshots} label={t('new.snapshots')} onchange={(on) => (snapshots = on)} /><span>{t('new.snapshots')}</span></label>
      </div>
    {/if}

    {#if loader !== 'vanilla'}
      <div class="lbl">{t('new.loaderVersion')}</div>
      {#if loaderLoading}
        {#if lvGate.show}<Skeleton variant="box" w="100%" h={36} radius={0} />{/if}
      {:else if !loaderVersions.length}
        <p class="err">{t('new.noLoaderVersion')}</p>
      {:else}
        <div class="chips" role="radiogroup" aria-label={t('new.loaderVersion')}>
          {#each [['stable', 'new.lv.stable'], ['latest', 'new.lv.latest'], ['other', 'new.lv.other']] as const as [k, key] (k)}
            <button type="button" role="radio" aria-checked={lvMode === k} class="chip" class:on={lvMode === k} onclick={() => (lvMode = k)}>
              {#if lvMode === k}<CheckIcon weight="bold" size={14} aria-hidden="true" />{/if}{t(key)}
            </button>
          {/each}
        </div>
        {#if lvMode === 'other'}
          <MenuSelect id="np-lv" block mono value={loaderVersion} label={t('new.loaderVersion')} onchange={(v) => (otherVersion = v)}
            options={loaderVersions.map((lv) => ({ value: lv.version, label: `${lv.version}${lv.stable ? ` (${t('new.recommended')})` : ''}`, icon: TagIcon }))} />
        {:else}
          <p class="hint mono">{loaderVersion}</p>
        {/if}
      {/if}
    {/if}
    {#if error}<div class="err" role="alert">{error}</div>{/if}
  </div>

  <footer>
    <button class="btn ghost" type="button" onclick={close}>{t('new.cancel')}</button>
    <span class="sp"></span>
    <button class="btn accent" type="button" disabled={!canCreate} onclick={create}><PlusIcon weight="bold" size={16} aria-hidden="true" />{creating ? t('new.creating') : t('new.createInstance')}</button>
  </footer>
</dialog>

{#if pickIcon}
  <IconPicker profileId={null} {seed} tint={iconTone} initial={iconChoice} onchoose={(c, col) => { iconChoice = c; if (col) color = col; }} onclose={() => (pickIcon = false)} />
{/if}

<style>
  .dlg { width: min(560px, calc(100vw - 32px)); max-height: calc(100vh - 48px); position: fixed; --n: 16px; padding: 1px; color: var(--paper); overflow: hidden; }
  .dlg[open] { display: flex; flex-direction: column; }
  .dlg::backdrop { background: rgba(5, 6, 7, 0.7); }
  header, footer { flex: none; }
  header { display: flex; justify-content: space-between; align-items: center; padding: 16px 20px 14px; border-bottom: 1px solid var(--line); }
  h2 { font-size: 22px; }
  .body { display: grid; gap: 8px; padding: 18px 20px; overflow: auto; align-content: start; flex: 1 1 auto; min-height: 0; }
  .irow { display: flex; align-items: center; gap: 14px; margin-bottom: 6px; }
  .ibox { flex: none; display: block; }
  .ibtns { display: grid; gap: 6px; justify-items: start; }
  .lbl { font-size: 13px; font-weight: 600; color: var(--paper-dim); margin-top: 8px; }
  .chips { display: flex; gap: 6px; flex-wrap: wrap; }
  .chip { display: inline-flex; align-items: center; gap: 6px; height: 34px; padding: 0 14px; border: 1px solid var(--line); background: var(--ink-3); color: var(--paper-dim); font-weight: 600; }
  .chip:hover { color: var(--paper); }
  .chip.on { border-color: var(--accent-fill); color: var(--mango); background: color-mix(in srgb, var(--accent-fill) 12%, transparent); }
  .vrow { display: flex; gap: 12px; align-items: center; }
  .vrow :global(.ms) { flex: 1; }
  .snap { display: inline-flex; align-items: center; gap: 8px; font-size: var(--fs-sm); color: var(--paper-dim); white-space: nowrap; }
  footer { display: flex; gap: 8px; padding: 14px 20px; border-top: 1px solid var(--line); }
  .sp { flex: 1; }
</style>
