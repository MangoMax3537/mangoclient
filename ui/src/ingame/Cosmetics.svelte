<script lang="ts">
  // The launcher's Cosmetics page, in the game: the same SkinViewer (WebGL, lib/skin3d.ts) with the player's real skin, wearing the
  // picked cape, wings and hat; the launcher's toolbar right under it (Classic/Slim, pose, cape animation, reset view) and the
  // cosmetics switches below that; on the right the account's own Mojang capes, then the Mango capes, wings and hats. Skin upload,
  // model and Mojang cape go to Mojang through the game (with its own session); MangoClient's cosmetics go to the game.
  import ProhibitIcon from 'phosphor-svelte/lib/ProhibitIcon';
  import PersonSimpleIcon from 'phosphor-svelte/lib/PersonSimpleIcon';
  import PersonSimpleWalkIcon from 'phosphor-svelte/lib/PersonSimpleWalkIcon';
  import FlagIcon from 'phosphor-svelte/lib/FlagIcon';
  import ArrowCounterClockwiseIcon from 'phosphor-svelte/lib/ArrowCounterClockwiseIcon';
  import LockSimpleIcon from 'phosphor-svelte/lib/LockSimpleIcon';
  import CloudArrowUpIcon from 'phosphor-svelte/lib/CloudArrowUpIcon';
  import CircleNotchIcon from 'phosphor-svelte/lib/CircleNotchIcon';
  import SkinViewer from '../components/SkinViewer.svelte';
  import SkinThumb from '../components/SkinThumb.svelte';
  import BookmarkSimpleIcon from 'phosphor-svelte/lib/BookmarkSimpleIcon';
  import Seg from '../components/Seg.svelte';
  import Rows from './Rows.svelte';
  import CapeFront from './CapeFront.svelte';
  import { GLOWING_WINGS, hatModel, previewUrl, textureUrl } from '../lib/cosmetics';
  import { translate } from '../lib/i18n';
  import type { HatModel, Pose } from '../lib/skin3d';
  import { send, type MenuState, type Slot } from './bridge.svelte';

  let { ms }: { ms: MenuState } = $props();
  const t = (k: string, vars?: Record<string, string | number>) => translate(ms.lang, k, vars);
  let pose = $state<Pose>('idle');
  let capeAnim = $state(true);
  let viewer: SkinViewer | undefined = $state();
  let picker: HTMLInputElement | undefined = $state();

  const acc = $derived(ms.account);
  const worn = (slot: Slot) => ms.cosmetics.worn[slot] ?? '';
  // exclusive items only show to players who own them (the launcher does the same)
  // only what you own: a locked item (Mango+, Staff) is not shown at all
  const items = (slot: Slot) => ms.cosmetics.items.filter((i) => i.slot === slot && i.unlocked);
  const slim = $derived(acc ? acc.slim : ms.slim);
  const skinUrl = $derived(acc?.skin || ms.skin);
  // a Mango cape wins over the Mojang one, like in the game
  const mojangCape = $derived(acc?.capes.find((c) => c.active)?.url ?? null);
  // the cosmetics switches act on the preview as in the game: "Show Cosmetics" off shows none of ours, "Animate Wings" off stills them
  const optOn = (key: string) => { const o = ms.cosmetics.options.find((x) => x.key === key); return o ? !!o.value : true; };
  const showOurs = $derived(optOn('cosmetics'));
  const flap = $derived(optOn('cosmeticsFlap'));
  const capeUrl = $derived(showOurs && worn('cape') ? textureUrl('cape', worn('cape')) : mojangCape);
  const wingsUrl = $derived(showOurs && worn('wings') ? textureUrl('wings', worn('wings')) : null);
  // the same object for the same hat: a new one on every state push made the viewer reload the hat (and stutter)
  let hatCache: { id: string; v: { model: HatModel; url: string } | null } = { id: '', v: null };
  const hat = $derived.by(() => {
    const id = showOurs ? worn('hat') : '';
    if (id !== hatCache.id) {
      const model = id ? hatModel(id) : null, url = id ? textureUrl('hat', id) : null;
      hatCache = { id, v: model && url ? { model, url } : null };
    }
    return hatCache.v;
  });

  function upload(e: Event & { currentTarget: HTMLInputElement }) {
    const f = e.currentTarget.files?.[0];
    e.currentTarget.value = '';
    if (!f) return;
    const r = new FileReader();
    r.onload = () => {
      const s = String(r.result);
      const comma = s.indexOf(',');
      if (comma > 0) send({ t: 'uploadSkin', png: s.slice(comma + 1), slim });
    };
    r.readAsDataURL(f);
  }
</script>

<div class="skins">
  <header>
    <div class="ttl"><h1 class="display">{t('nav.skins')}</h1><div class="hint">{t('skins.sub')}</div></div>
    {#if acc}
      <div class="acts">
        <input bind:this={picker} class="sr-only" type="file" accept="image/png" onchange={upload} />
        <button class="btn accent" type="button" disabled={!!acc.busy || acc.loading} onclick={() => picker?.click()}>
          {#if acc.busy === 'upload'}<CircleNotchIcon class="spin" weight="bold" size={16} />{:else}<CloudArrowUpIcon weight="bold" size={16} />{/if}{t('skins.upload')}
        </button>
      </div>
    {/if}
  </header>
  {#if acc?.error}<div class="err" role="alert">{acc.error}</div>{/if}
  <div class="layout">
    <div class="stagecol">
      <section class="stage" aria-label={t('skins.viewer')}>
        <SkinViewer bind:this={viewer} {skinUrl} {capeUrl} {slim} {wingsUrl} wingsGlow={GLOWING_WINGS.has(worn('wings'))} wingsFlap={flap} {hat} {pose} {capeAnim} label={ms.player} />
      </section>
      <div class="tools" role="toolbar" aria-label={t('skins.toolbar')}>
        {#if acc}
          <Seg label={t('skins.model')} value={slim ? 'slim' : 'classic'} idPrefix="skmodel"
            options={[{ value: 'classic', label: t('skins.classic') }, { value: 'slim', label: t('skins.slim') }]}
            onchange={(v) => { if (!acc.busy && (v === 'slim') !== slim) send({ t: 'variant', slim: v === 'slim' }); }} />
        {/if}
        <span class="grow"></span>
        <div class="grp" role="group">
          <button type="button" class="ib" aria-pressed={pose === 'idle'} aria-label={t('skins.pose.idle')} onclick={() => (pose = 'idle')}><PersonSimpleIcon weight="bold" size={18} /></button>
          <button type="button" class="ib" aria-pressed={pose === 'walking'} aria-label={t('skins.pose.walking')} onclick={() => (pose = 'walking')}><PersonSimpleWalkIcon weight="bold" size={18} /></button>
        </div>
        <button type="button" class="ib solo" aria-pressed={capeAnim} aria-disabled={!capeUrl ? 'true' : undefined} aria-label={t('skins.capeAnim')} onclick={() => { if (capeUrl) capeAnim = !capeAnim; }}><FlagIcon weight="bold" size={18} /></button>
        <button type="button" class="ib solo" aria-label={t('skins.resetView')} onclick={() => viewer?.resetView()}><ArrowCounterClockwiseIcon weight="bold" size={18} /></button>
      </div>
      {#if ms.cosmetics.options.length}
        <div class="opts"><Rows options={ms.cosmetics.options} lang={ms.lang} /></div>
      {/if}
    </div>

    <div class="side">
      <div class="sidescroll">
        {#if acc && ms.cosmetics.libraryAvailable}
          <!-- the launcher's skin library, as on its Cosmetics page: save the current skin, wear a saved one -->
          <section>
            <div class="sh"><h2>{t('skins.library')}</h2>
              <button class="btn small" type="button" disabled={ms.cosmetics.saving || !acc.skin} onclick={() => send({ t: 'librarySave' })}>
                {#if ms.cosmetics.saving}<CircleNotchIcon class="spin" weight="bold" size={14} />{:else}<BookmarkSimpleIcon weight="bold" size={14} />{/if}{t('skins.save')}
              </button>
            </div>
            {#if ms.cosmetics.library.length}
              <ul class="lib">
                {#each ms.cosmetics.library as sk (sk.id)}
                  <li class="card nb" style:--n="8px">
                    <div class="thumb"><SkinThumb url={sk.url} slim={sk.slim} label={sk.name} /></div>
                    <div class="meta"><b class="n" title={sk.name}>{sk.name}</b><span class="v mono">{sk.slim ? t('skins.slim') : t('skins.classic')}</span></div>
                    <button class="btn small" type="button" disabled={!!acc.busy} aria-label={t('skins.apply', { name: sk.name })} onclick={() => send({ t: 'libraryWear', id: sk.id })}>{t('skins.applyShort')}</button>
                  </li>
                {/each}
              </ul>
            {:else}
              <p class="hint">{t('skins.libEmpty')}</p>
            {/if}
          </section>
        {/if}
        {#each [['cape', 'cos.capes'], ['wings', 'cos.wings'], ['hat', 'cos.hats']] as const as [slot, key] (slot)}
          {@const list = items(slot)}
          {#if list.length}
            <section>
              <div class="sh"><h2>{t(key)}</h2></div>
              <ul class="capes" role="radiogroup" aria-label={t(key)}>
                <li>
                  <button class="cape none" type="button" role="radio" aria-checked={!worn(slot)} onclick={() => send({ t: 'wear', slot, id: '' })}>
                    <span class="cimg cos"><ProhibitIcon weight="bold" size={26} /></span>
                    <span class="cn">{t('cos.none')}</span>
                  </button>
                </li>
                {#each list as it (it.id)}
                  <li>
                    <button class="cape" type="button" role="radio" aria-checked={worn(slot) === it.id} onclick={() => send({ t: 'wear', slot, id: it.id })}>
                      <span class="cimg cos">{#if previewUrl(slot, it.id)}<img src={previewUrl(slot, it.id)} alt="" draggable="false" />{/if}</span>
                      <span class="cn">{it.name}</span>
                      {#if it.need}<span class="tag"><LockSimpleIcon weight="bold" size={11} />{it.need}</span>{/if}
                    </button>
                  </li>
                {/each}
              </ul>
            </section>
          {/if}
        {/each}
        {#if acc && acc.capes.length}
          <section>
            <div class="sh"><h2>{t('skins.capes')}</h2></div>
            <ul class="capes" role="radiogroup" aria-label={t('skins.capes')} aria-busy={acc.busy === 'cape'}>
              <li>
                <button class="cape none" type="button" role="radio" aria-checked={!mojangCape} disabled={!!acc.busy} onclick={() => send({ t: 'mojangCape', id: '' })}>
                  <span class="cimg"><ProhibitIcon weight="bold" size={26} /></span>
                  <span class="cn">{t('skins.noCape')}</span>
                </button>
              </li>
              {#each acc.capes as c (c.id)}
                <li>
                  <button class="cape" type="button" role="radio" aria-checked={c.active} disabled={!!acc.busy} onclick={() => send({ t: 'mojangCape', id: c.id })}>
                    <span class="cimg"><CapeFront url={c.url} /></span>
                    <span class="cn">{c.alias}</span>
                  </button>
                </li>
              {/each}
            </ul>
          </section>
        {/if}
      </div>
    </div>
  </div>
</div>

<style>
  /* the launcher's Skins.svelte layout and cards, as they are there */
  .skins { flex: 1; min-height: 0; overflow: hidden; display: flex; flex-direction: column; gap: var(--s-4); }
  header { display: flex; justify-content: space-between; align-items: flex-end; gap: 16px; flex-wrap: wrap; padding-right: 40px; }
  h1 { font-size: var(--fs-3xl); }
  .acts { display: flex; gap: 8px; }
  .err { color: var(--tomato); font-size: var(--fs-sm); }
  .layout { flex: 1 1 0; min-height: 0; display: grid; grid-template-columns: minmax(280px, 360px) minmax(0, 1fr); grid-template-rows: minmax(0, 1fr); gap: var(--s-5); align-items: stretch; }
  /* the viewer, its toolbar right under the figure, the switches under that: all without scrolling */
  .stagecol { display: flex; flex-direction: column; gap: 10px; min-width: 0; min-height: 0; overflow-y: auto; padding: 0 12px 16px 0; scrollbar-gutter: stable; }
  .stage { position: relative; flex: 1 1 auto; min-height: 240px; max-height: 420px; }
  .stage :global(.viewer) { position: absolute; inset: 0; z-index: 1; }
  .tools { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; flex: none; }
  .opts { flex: none; }
  .opts :global(.set-sections) { gap: 0; }
  .grow { flex: 1; }
  .grp { display: inline-flex; border: 1px solid var(--line); background: var(--ink-1); }
  .ib { width: 34px; height: 32px; display: grid; place-items: center; color: var(--paper-dim); transition: background var(--dur) var(--ease), color var(--dur) var(--ease); }
  .ib.solo { border: 1px solid var(--line); background: var(--ink-1); }
  .ib:hover:not([aria-disabled='true']) { background: var(--ink-3); color: var(--paper); }
  .ib[aria-pressed='true'] { background: var(--ink-4); color: var(--mango); box-shadow: inset 0 -2px 0 var(--accent-fill); }
  .ib[aria-disabled='true'] { opacity: 0.45; }
  .side { min-width: 0; min-height: 0; display: flex; flex-direction: column; }
  .sidescroll { flex: 1; min-height: 0; overflow-y: auto; display: grid; gap: var(--s-5); align-content: start; padding: 0 16px 24px 0; scrollbar-gutter: stable; }
  section { display: grid; gap: var(--s-3); }
  .sh { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; }
  h2 { font-size: var(--fs-xl); }
  .lib { list-style: none; margin: 0; padding: 0; display: grid; grid-template-columns: repeat(auto-fill, minmax(128px, 1fr)); gap: 10px; }
  .card { display: grid; grid-template-columns: minmax(0, 1fr); gap: 8px; padding: 11px; --fill: rgba(17, 19, 22, 0.62); }
  .thumb { height: 120px; min-width: 0; display: flex; align-items: center; justify-content: center; background: var(--ink-3); padding: 8px; overflow: hidden; }
  .thumb :global(.t3) { max-width: 100%; max-height: 100%; width: auto; height: auto; }
  .meta { display: grid; gap: 1px; min-width: 0; }
  .n { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-weight: 600; }
  .v { font-size: var(--fs-xs); color: var(--paper-mute); }
  .capes { list-style: none; margin: 0; padding: 0; display: flex; flex-wrap: wrap; gap: 10px; }
  .cape { position: relative; display: grid; justify-items: center; gap: 6px; width: 108px; padding: 10px 8px 8px; background: rgba(17, 19, 22, 0.62); border: 1px solid var(--line); transition: border-color var(--dur) var(--ease), background var(--dur) var(--ease); }
  .cape:hover:not(:disabled) { background: var(--ink-3); }
  .cape:disabled { opacity: 0.6; }
  .cape[aria-checked='true'] { border-color: var(--accent-fill); background: var(--ink-3); }
  .cimg { display: grid; place-items: center; width: 60px; height: 96px; color: var(--paper-mute); }
  .cimg.cos { width: 84px; height: 84px; }
  .cimg.cos img { width: 100%; height: 100%; object-fit: contain; image-rendering: pixelated; }
  .cn { font-size: var(--fs-sm); text-align: center; line-height: 1.2; overflow-wrap: anywhere; }
  .tag { position: absolute; left: 6px; top: 6px; display: inline-flex; align-items: center; gap: 3px; padding: 1px 5px; font-size: 10px; font-weight: 700; background: var(--accent-fill); color: var(--on-fill); }
</style>
