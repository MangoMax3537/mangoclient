<script lang="ts">
  // MangoConfig's menu in the game, in the launcher's look: a window over the blurred game, with the wide rail on the left (brand, pages, the player), the page on the
  // right over the blurred game behind the launcher's full-window scrim. Pages are cards (mods and modules) with their settings in
  // place, rows (Video, Controls, Settings), or Cosmetics (the launcher's own page). Esc closes it (the game handles that key).
  import MagnifyingGlassIcon from 'phosphor-svelte/lib/MagnifyingGlassIcon';
  import ArrowLeftIcon from 'phosphor-svelte/lib/ArrowLeftIcon';
  import ArrowCounterClockwiseIcon from 'phosphor-svelte/lib/ArrowCounterClockwiseIcon';
  import ArrowsOutCardinalIcon from 'phosphor-svelte/lib/ArrowsOutCardinalIcon';
  import GearIcon from 'phosphor-svelte/lib/GearIcon';
  import XIcon from 'phosphor-svelte/lib/XIcon';
  import CaretUpDownIcon from 'phosphor-svelte/lib/CaretUpDownIcon';
  import CircleNotchIcon from 'phosphor-svelte/lib/CircleNotchIcon';
  import Toggle from '../components/Toggle.svelte';
  import Rows from './Rows.svelte';
  import Cosmetics from './Cosmetics.svelte';
  import Vanilla from './Vanilla.svelte';
  import Wall from './Wall.svelte';
  import { brandIcon } from '../lib/fallbackImage';
  import { translate } from '../lib/i18n';
  import { menu, send, type EntryView } from './bridge.svelte';
  import { FALLBACK, ICONS, PAGE_ICONS, SLASHED } from './icons';
  import { autoWallpaper, wallpapers } from '../lib/wallpapers';
  import { FULL_BLUR, FULL_DIM } from '../lib/bgMode';

  const s = $derived(menu.state);
  const t = (k: string) => translate(s?.lang ?? 'de', k);
  let query = $state('');
  let detail = $state<string | null>(null);
  const page = $derived(s ? s.categories[s.category] : null);
  // the pages in groups that belong together: what changes the game, the game's own settings, you; the client's settings at the foot
  const GROUPS: { key: string; ids: string[] }[] = [
    { key: 'ingame.group.modules', ids: ['mods', 'hud', 'overlays', 'pvp', 'visuals', 'lyrics'] },
    { key: 'ingame.group.you', ids: ['cosmetics'] },
    { key: 'ingame.group.game', ids: ['minecraft', 'video', 'controls'] },
  ];
  const groups = $derived.by(() => {
    const cats = s?.categories ?? [];
    const placed = new Set(GROUPS.flatMap((g) => g.ids).concat('client'));
    const out = GROUPS.map((g) => ({ key: g.key, items: g.ids.map((id) => cats.findIndex((c) => c.id === id)).filter((i) => i >= 0) }));
    // a page this list does not know yet still shows, under the modules
    cats.forEach((c, i) => { if (!placed.has(c.id)) out[0].items.push(i); });
    return out;
  });
  const settingsIndex = $derived(s ? s.categories.findIndex((c) => c.id === 'client') : -1);
  // the launcher's background for this instance (same rule: by Minecraft version, then by instance), dimmed and blurred like there
  // the background the launcher shows for this instance, with its dim and blur; it follows a change made in the launcher
  const bg = $derived.by(() => {
    if (!s) return null;
    const b = s.background;
    if (b?.kind === 'none') return null;
    const auto = autoWallpaper(wallpapers, s.mc, s.instance)?.wallpaper ?? null;
    const url = b?.kind === 'image' && b.url ? b.url : b?.kind === 'wallpaper' ? (wallpapers.find((w) => w.id === b.id)?.url ?? auto?.url) : auto?.url;
    return url ? { url, dim: b?.dim ?? FULL_DIM, blur: b?.blur ?? FULL_BLUR } : null;
  });
  const entry = $derived.by<EntryView | null>(() => {
    if (!s || !detail) return null;
    for (const c of s.categories) for (const e of c.entries) if (e.id === detail) return e;
    return null;
  });
  const EntryIcon = $derived((entry?.icon && ICONS[entry.icon]) || FALLBACK);
  const matches = $derived.by(() => {
    const q = query.trim().toLowerCase();
    if (!s || !q) return null;
    const out: EntryView[] = [];
    // an entry that sits on two pages is found once
    const seen = new Set<string>();
    for (const c of s.categories) for (const e of c.entries) if (!seen.has(e.id) && e.name.toLowerCase().includes(q)) { seen.add(e.id); out.push(e); }
    return out;
  });
  function open(i: number) { detail = null; query = ''; send({ t: 'page', index: i }); }
  function card(e: EntryView) { if (e.hasSettings) detail = e.id; else send({ t: 'toggle', entry: e.id }); }
</script>

{#if s}
  <!-- a click beside the window closes it, like Esc -->
  <!-- svelte-ignore a11y_click_events_have_key_events, a11y_no_static_element_interactions -->
  <div class="backdrop" role="presentation" onclick={(e) => { if (e.target === e.currentTarget) send({ t: 'close' }); }}>
  <div class="shell nb" style:--n="14px" role="dialog" aria-label="MangoConfig">
    <Wall url={bg?.url ?? null} blur={bg?.blur ?? 0} dim={bg ? bg.dim : 0} />
    <button class="close" type="button" aria-label={t('ingame.close')} onclick={() => send({ t: 'close' })}><XIcon weight="bold" size={18} /></button>
    <nav class="rail" aria-label="MangoConfig">
      <div class="brand"><img class="px" src={brandIcon(48)} alt="" /><span>MangoConfig</span></div>
      {#snippet navItem(i: number)}
        {@const c = s!.categories[i]}
        {@const Icon = PAGE_ICONS[c.id] ?? FALLBACK}
        <li class:on={i === s!.category && !matches}>
          <button type="button" class="nav" onclick={() => open(i)}><Icon weight="bold" size={20} /><span class="lbl">{c.name}</span></button>
        </li>
      {/snippet}
      <div class="groups">
        {#each groups as g (g.key)}
          {#if g.items.length}
            <div class="grp">
              <div class="gh">{t(g.key)}</div>
              <ul>{#each g.items as i (i)}{@render navItem(i)}{/each}</ul>
            </div>
          {/if}
        {/each}
      </div>
      <div class="foot">
        {#if settingsIndex >= 0}<ul>{@render navItem(settingsIndex)}</ul>{/if}
        <div class="acc" class:open={s.switcher?.open}>
          {#if s.switcher?.open}
            <!-- the accounts open right above the player, as wide as it: Microsoft and offline ones apart -->
            <div class="accs" role="listbox" aria-label={t('ingame.accounts')}>
              {#each [['microsoft', 'accounts.msa'], ['offline', 'accounts.offline']] as const as [kind, label] (kind)}
                {@const list = s.switcher.accounts.filter((a) => a.kind === kind)}
                {#if list.length}
                  <div class="gh">{t(label)}</div>
                  {#each list as a (a.uuid)}
                    <button class="pick" class:active={a.current} type="button" role="option" aria-selected={a.current}
                      disabled={a.current || s.switcher.inWorld || !!s.switcher.busy} onclick={() => send({ t: 'switch', uuid: a.uuid })}>
                      {#if a.current}<span class="face sm" style:--skin={s.skin ? `url("${s.skin}")` : 'none'}></span>{:else}<img class="px face sm" src={brandIcon(48)} alt="" />{/if}
                      <b>{a.name}</b>
                      {#if s.switcher.busy === a.uuid}<CircleNotchIcon class="spin" weight="bold" size={14} />{/if}
                    </button>
                  {/each}
                {/if}
              {/each}
              {#if s.switcher.inWorld}<p class="hint note">{t('ingame.switchOutside')}</p>{/if}
              {#if s.switcher.error}<p class="err note" role="alert">{s.switcher.error}</p>{/if}
            </div>
          {/if}
          <button class="who" type="button" disabled={!s.switcher} aria-expanded={s.switcher?.open ?? false} onclick={() => send({ t: 'accounts', open: !s.switcher?.open })}>
            <span class="face" style:--skin={s.skin ? `url("${s.skin}")` : 'none'}></span><span class="nm">{s.player}</span>
            {#if s.switcher}<CaretUpDownIcon weight="bold" size={14} />{/if}
          </button>
        </div>
      </div>
    </nav>

    <main>
      {#if entry}
        <header>
          <button class="btn ghost icon" type="button" aria-label={t('new.back')} onclick={() => (detail = null)}><ArrowLeftIcon weight="bold" size={18} /></button>
          <span class="eicon" class:on={entry.enabled}><EntryIcon weight="bold" size={22} /></span>
          <h1 class="display">{entry.name}</h1>
          <span class="grow"></span>
          {#if entry.changed}<button class="btn" type="button" onclick={() => send({ t: 'reset', entry: entry.id })}><ArrowCounterClockwiseIcon weight="bold" size={16} />{t('ingame.reset')}</button>{/if}
          <Toggle checked={entry.enabled} label={entry.name} onchange={() => send({ t: 'toggle', entry: entry.id })} />
        </header>
        <div class="scroll"><Rows options={entry.options} lang={s.lang} /></div>
      {:else if page?.kind === 'wardrobe' && !matches}
        <Cosmetics ms={s} />
      {:else if page?.kind === 'vanilla'}
        <Vanilla ms={s} title={page.name} />
      {:else}
        <header>
          <h1 class="display">{matches ? t('ingame.results') : page?.name}</h1>
          <span class="grow"></span>
          {#if page?.id === 'hud' && !matches}
            <button class="btn accent" type="button" onclick={() => send({ t: 'editHud' })}><ArrowsOutCardinalIcon weight="bold" size={16} />{t('ingame.editHud')}</button>
          {/if}
          <label class="search">
            <MagnifyingGlassIcon weight="bold" size={16} />
            <input class="field" type="search" placeholder={t('ingame.search')} bind:value={query} />
            {#if query}<button class="clear" type="button" aria-label={t('ingame.clear')} onclick={() => (query = '')}><XIcon weight="bold" size={14} /></button>{/if}
          </label>
        </header>
        <div class="scroll">
          {#if matches || page?.kind === 'grid'}
            <ul class="grid">
              {#each matches ?? page?.entries ?? [] as e (e.id)}
                {@const Icon = (e.icon && ICONS[e.icon]) || FALLBACK}
                <li class="card" class:on={e.enabled}>
                  <button class="hit" type="button" aria-label={e.name} onclick={() => card(e)}></button>
                  <div class="ctop">
                    <span class="cicon" class:slash={e.icon && SLASHED.has(e.icon)}><Icon weight="bold" size={22} /></span>
                    <span class="grow"></span>
                    {#if e.hasSettings}<button class="btn small ghost gear" type="button" aria-label={t('ingame.settings')} onclick={() => (detail = e.id)}><GearIcon weight="bold" size={16} /></button>{/if}
                  </div>
                  <b class="cname">{e.name}</b>
                  <p class="cdesc">{e.description}</p>
                  <button class="state" class:on={e.enabled} type="button" aria-pressed={e.enabled} aria-label={e.name} onclick={() => send({ t: 'toggle', entry: e.id })}>{e.enabled ? t('ingame.enabled') : t('ingame.disabled')}</button>
                </li>
              {/each}
            </ul>
          {:else if page}
            <Rows options={page.options} lang={s.lang} />
          {/if}
        </div>
      {/if}
    </main>
  </div>
  </div>
{/if}

<style>
  :global(html), :global(body) { background: transparent !important; }
  /* thin scrollbars that sit in their own lane, without the launcher's dark rim (it looked like a stray border on the window) */
  :global(::-webkit-scrollbar) { width: 6px; height: 6px; }
  :global(::-webkit-scrollbar-thumb) { background: rgba(255, 255, 255, 0.16); border: 0; }
  :global(::-webkit-scrollbar-thumb:hover) { background: rgba(255, 255, 255, 0.28); }
  :global(::-webkit-scrollbar-track) { background: transparent; }
  /* the launcher's full-window background: the (blurred) world behind the strong uniform scrim (bgMode FULL_DIM) */
  /* the game stays visible around the window, blurred by the game and dimmed a little */
  .backdrop { position: fixed; inset: 0; display: grid; place-items: center; background: rgba(11, 12, 14, 0.45); }
  /* the window: the launcher's window surface with its notched hairline frame (.nb) */
  .shell { position: relative; width: min(1180px, calc(100vw - 64px)); height: min(760px, calc(100vh - 64px)); display: flex; --fill: var(--ink-0); color: var(--paper);
    animation: pop 160ms var(--ease) both; }
  @keyframes pop { from { opacity: 0; transform: scale(0.985); } }
  @media (prefers-reduced-motion: reduce) { .shell { animation: none; } }
  /* the launcher's full-window background inside the window: the wallpaper, blurred, under its strong uniform scrim */
  /* clipped to the window's notched outline: the blur's soft edge and the corners never show outside it (that glowed) */
  .shell > :global(:not(.wall, .scrim, .close)) { position: relative; z-index: 1; }
  .shell { overflow: hidden; }
  .close { position: absolute; right: 12px; top: 12px; z-index: 5; width: 32px; height: 32px; display: grid; place-items: center; color: var(--paper-mute); transition: background var(--dur) var(--ease), color var(--dur) var(--ease); }
  .close:hover { background: var(--ink-3); color: var(--paper); }
  .rail { width: 220px; flex: none; display: flex; flex-direction: column; gap: 10px; padding: 14px 10px 12px; margin: 1px 0 1px 1px; background: rgba(17, 19, 22, 0.72); border-right: 1px solid var(--line-soft); }
  .brand { display: flex; align-items: center; gap: 10px; padding: 4px 8px 12px; font: 700 18px/1 var(--font-display); letter-spacing: -0.02em; color: var(--brand-gold); }
  .brand img { width: 24px; height: 24px; }
  ul { list-style: none; margin: 0; padding: 0; display: grid; gap: 6px; }
  li { position: relative; }
  .nav { width: 100%; height: 44px; display: flex; align-items: center; gap: 12px; padding: 0 11px; color: var(--paper-dim); text-align: left;
    clip-path: polygon(0 0, calc(100% - 8px) 0, 100% 8px, 100% 100%, 8px 100%, 0 calc(100% - 8px)); transition: background var(--dur) var(--ease), color var(--dur) var(--ease); }
  .nav:hover { background: var(--ink-3); color: var(--paper); }
  li.on .nav { color: var(--mango); background: var(--ink-3); }
  li.on::before { content: ''; position: absolute; left: -10px; top: 8px; bottom: 8px; width: 3px; background: var(--accent-fill); z-index: 1; }
  .lbl { font-weight: 600; font-size: var(--fs-md); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .groups { display: grid; gap: 14px; overflow-y: auto; min-height: 0; flex: 1; align-content: start; padding-right: 6px; scrollbar-gutter: stable; }
  .grp { display: grid; gap: 4px; }
  .gh { padding: 0 11px; font-size: var(--fs-xs); font-weight: 700; letter-spacing: 0.06em; text-transform: uppercase; color: var(--paper-mute); }
  .foot { display: grid; gap: 8px; }
  .acc { border-top: 1px solid var(--line); }
  .acc.open { border-top-color: transparent; }
  .who { width: 100%; display: flex; align-items: center; gap: 12px; padding: 10px 8px; color: var(--paper); text-align: left; transition: background var(--dur) var(--ease); }
  .who:not(:disabled):hover, .acc.open .who { background: var(--ink-3); }
  .who :global(svg) { margin-left: auto; color: var(--paper-mute); }
  /* the account list grows upwards out of the player row, the same width, like a dropdown */
  .accs { display: grid; gap: 2px; padding: 8px 0 6px; background: var(--ink-2); border: 1px solid var(--line); border-bottom: 0; }
  .accs .gh { padding: 6px 10px 2px; }
  .pick { width: 100%; display: flex; align-items: center; gap: 10px; height: 38px; padding: 0 10px; text-align: left; color: var(--paper); transition: background var(--dur) var(--ease); }
  .pick b { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-weight: 600; }
  .pick:not(:disabled):hover, .pick.active { background: var(--ink-3); }
  .pick.active { box-shadow: inset 2px 0 0 var(--accent-fill); }
  .face.sm { width: 24px; height: 24px; background-size: 192px auto, 192px auto; background-position: -120px -24px, -24px -24px; }
  img.face.sm { background: none; }
  .note { margin: 4px 10px 0; font-size: var(--fs-xs); }
  .err { color: var(--tomato); }
  /* the head from the player's skin: face, then the hat layer over it (64x64 skin drawn 4x, so 8 px of skin = 32 px) */
  .face { width: 32px; height: 32px; flex: none; background-color: var(--ink-4); background-image: var(--skin), var(--skin); background-size: 256px auto, 256px auto;
    background-position: -160px -32px, -32px -32px; background-repeat: no-repeat; image-rendering: pixelated; }
  .nm { font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

  main { flex: 1; min-width: 0; display: flex; flex-direction: column; padding: var(--s-5) 56px 0 32px; gap: var(--s-4); }
  header { display: flex; align-items: center; gap: 12px; flex: none; }
  h1 { font-size: var(--fs-3xl); }
  .grow { flex: 1; }
  .icon { width: 36px; padding: 0; }
  .eicon { display: grid; place-items: center; width: 40px; height: 40px; background: var(--ink-3); border: 1px solid var(--line); color: var(--paper-dim); }
  .eicon.on { color: var(--mango); }
  .search { position: relative; width: min(280px, 32vw); }
  .search :global(svg) { position: absolute; left: 12px; top: 10px; color: var(--paper-mute); pointer-events: none; }
  .search .field { width: 100%; padding-left: 36px; }
  .search .clear { position: absolute; right: 8px; top: 8px; width: 20px; height: 20px; display: grid; place-items: center; color: var(--paper-mute); }
  .search .clear :global(svg) { position: static; }
  /* the scrollbar gets its own lane beside the content instead of lying over the switches */
  .scroll { flex: 1; min-height: 0; overflow-y: auto; padding: 0 16px 24px 0; scrollbar-gutter: stable; }

  .grid { list-style: none; margin: 0; padding: 0; display: grid; grid-template-columns: repeat(auto-fill, minmax(250px, 1fr)); gap: 12px; align-items: stretch; }
  /* a module: flat and see-through, a plain 1 px frame (an inset shadow: it stays whole at the game's fractional zoom) with the
     launcher's notch cut into the top right, its diagonal drawn by ::after. A click anywhere opens its settings (or switches it). */
  .card { --cut: 12px; --edge: var(--line); position: relative; display: grid; grid-template-rows: auto auto 1fr auto; gap: 6px; padding: 14px; min-height: 164px;
    background: rgba(17, 19, 22, 0.38); box-shadow: inset 0 0 0 1px var(--edge);
    clip-path: polygon(0 0, calc(100% - var(--cut)) 0, 100% var(--cut), 100% 100%, 0 100%);
    transition: background var(--dur) var(--ease); }
  .card::after { content: ''; position: absolute; top: 0; right: 0; width: var(--cut); height: var(--cut); pointer-events: none;
    background: linear-gradient(to top right, transparent calc(50% - 0.75px), var(--edge) calc(50% - 0.75px), var(--edge) calc(50% + 0.75px), transparent calc(50% + 0.75px)); }
  .card:hover { background: rgba(28, 31, 36, 0.55); --edge: rgba(255, 255, 255, 0.16); }
  .hit { position: absolute; inset: 0; z-index: 0; }
  .card > :not(.hit) { position: relative; z-index: 1; }
  .card > .cname, .card > .cdesc, .ctop > .cicon { pointer-events: none; }
  .ctop { display: flex; align-items: flex-start; gap: 8px; }
  .cicon { position: relative; display: grid; place-items: center; width: 40px; height: 40px; flex: none; background: rgba(38, 42, 49, 0.4); border: 1px solid var(--line); color: var(--paper-dim); }
  .card.on .cicon { color: var(--mango); }
  .cicon.slash::after { content: ''; position: absolute; left: 10px; right: 10px; top: 50%; height: 2px; background: currentColor; transform: rotate(45deg); box-shadow: 0 0 0 2px var(--ink-3); }
  .cname { font-weight: 600; font-size: var(--fs-lg); line-height: 1.2; }
  .cdesc { margin: 0; color: var(--paper-mute); font-size: var(--fs-sm); line-height: 1.4; display: -webkit-box; -webkit-line-clamp: 2; line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
  .gear { width: 28px; height: 28px; padding: 0; margin: -4px -4px 0 0; color: var(--paper-mute); }
  /* on / off: one wide button across the card's foot, filled with the accent while the module is on */
  .state { align-self: end; width: 100%; height: 34px; font: 700 12px var(--font-mono); letter-spacing: 0.12em; color: var(--paper-dim);
    background: rgba(38, 42, 49, 0.45); border: 1px solid var(--line); transition: background var(--dur) var(--ease), color var(--dur) var(--ease), border-color var(--dur) var(--ease); }
  .state:hover { color: var(--paper); border-color: rgba(255, 255, 255, 0.22); }
  .state.on { color: var(--on-fill); background: var(--accent-fill); border-color: var(--accent-fill); }
  .state.on:hover { filter: brightness(1.06); }
  .gear:hover { color: var(--paper); }
  @media (prefers-reduced-motion: reduce) { .card { transition: none; } }
</style>
