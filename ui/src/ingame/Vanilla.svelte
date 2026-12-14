<script lang="ts">
  // Minecraft's own options in the launcher's look, in vanilla's own structure: an overview (the options screen's own options, then
  // one card per area: skin, sound, video, controls, language, chat, ...) and a page per area. An area's page lists its options as
  // the launcher's Settings page does (sections with an eyebrow heading, name left, control right, "On this page" on the right); the
  // key binds and the languages have pages of their own. An area a mod replaced (Sodium's video settings) or a screen that is not
  // a list of options (resource packs, credits) is a card that opens that screen. The data is VanillaOptions.java's.
  import { untrack, type Component } from 'svelte';
  import MagnifyingGlassIcon from 'phosphor-svelte/lib/MagnifyingGlassIcon';
  import XIcon from 'phosphor-svelte/lib/XIcon';
  import CaretRightIcon from 'phosphor-svelte/lib/CaretRightIcon';
  import ArrowLeftIcon from 'phosphor-svelte/lib/ArrowLeftIcon';
  import ArrowSquareOutIcon from 'phosphor-svelte/lib/ArrowSquareOutIcon';
  import ArrowCounterClockwiseIcon from 'phosphor-svelte/lib/ArrowCounterClockwiseIcon';
  import WarningIcon from 'phosphor-svelte/lib/WarningIcon';
  import LockIcon from 'phosphor-svelte/lib/LockIcon';
  import LockOpenIcon from 'phosphor-svelte/lib/LockOpenIcon';
  import TShirt from 'phosphor-svelte/lib/TShirtIcon';
  import SpeakerHigh from 'phosphor-svelte/lib/SpeakerHighIcon';
  import Monitor from 'phosphor-svelte/lib/MonitorIcon';
  import GameController from 'phosphor-svelte/lib/GameControllerIcon';
  import Translate from 'phosphor-svelte/lib/TranslateIcon';
  import ChatText from 'phosphor-svelte/lib/ChatTextIcon';
  import Package from 'phosphor-svelte/lib/PackageIcon';
  import Person from 'phosphor-svelte/lib/PersonIcon';
  import ChartBar from 'phosphor-svelte/lib/ChartBarIcon';
  import Info from 'phosphor-svelte/lib/InfoIcon';
  import Globe from 'phosphor-svelte/lib/GlobeIcon';
  import TextAa from 'phosphor-svelte/lib/TextAaIcon';
  import SlidersHorizontal from 'phosphor-svelte/lib/SlidersHorizontalIcon';
  import PuzzlePiece from 'phosphor-svelte/lib/PuzzlePieceIcon';
  import Keyboard from 'phosphor-svelte/lib/KeyboardIcon';
  import Toggle from '../components/Toggle.svelte';
  import Seg from '../components/Seg.svelte';
  import MenuSelect from '../components/MenuSelect.svelte';
  import { translate } from '../lib/i18n';
  import { activeSection, type SectionTop } from '../lib/scrollspy';
  import { send, type MenuState, type VanillaPage, type VanillaRow } from './bridge.svelte';

  let { ms, title }: { ms: MenuState; title: string } = $props();
  const t = (k: string, vars?: Record<string, string | number>) => translate(ms.lang, k, vars);
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  const ICON: Record<string, Component<any>> = {
    skin: TShirt, sound: SpeakerHigh, video: Monitor, controls: GameController, language: Translate, chat: ChatText, packs: Package,
    accessibility: Person, telemetry: ChartBar, credits: Info, online: Globe, font: TextAa, other: SlidersHorizontal, mod: PuzzlePiece,
  };

  const v = $derived(ms.vanilla ?? null);
  // where the page is: the overview, an area, or the key binds (reached from controls); kept while the game's state updates
  let at = $state<string | null>(null);
  // the way back: the overview, or the area a page was opened from (controls, for the key binds)
  let trail: (string | null)[] = [];
  const keysPage = $derived<VanillaPage>({ id: 'keys', title: v?.pages.flatMap((p) => p.rows ?? []).find((r) => r.kind === 'page')?.label ?? 'Key Binds', icon: 'controls', kind: 'keys' });
  const page = $derived(!at || !v ? null : at === 'keys' ? keysPage : (v.pages.find((p) => p.id === at) ?? null));
  function show(id: string | null) { at = id; query = ''; scroller?.scrollTo({ top: 0 }); }
  function go(id: string | null) { trail.push(at); show(id); }
  function back() { show(trail.pop() ?? null); }
  // the game's options button always lands on the overview, wherever the page was
  // a page mounted by that opening starts on the overview anyway: only later openings count
  let seenSeq = untrack(() => ms.settingsSeq ?? 0);
  $effect(() => {
    const seq = ms.settingsSeq ?? 0;
    if (seq !== seenSeq) { seenSeq = seq; trail = []; show(null); }
  });

  let query = $state('');
  const q = $derived(query.trim().toLowerCase());
  const hit = (s: string) => s.toLowerCase().includes(q);

  // --- rows: an area's options, grouped by their sub headings into sections ---------------------------------------
  type Section = { id: string; title: string; rows: VanillaRow[] };
  function sectionsOf(rows: VanillaRow[], first: string): Section[] {
    const out: Section[] = [];
    for (const r of rows) {
      if (r.kind === 'heading') { out.push({ id: `s${out.length}`, title: r.label, rows: [] }); continue; }
      if (!out.length) out.push({ id: 's0', title: first, rows: [] });
      if (!q || hit(r.label)) out[out.length - 1].rows.push(r);
    }
    return out.filter((s) => s.rows.length);
  }
  const count = (p: VanillaPage) => (p.rows ?? []).filter((r) => r.kind !== 'heading').length;
  const pageSections = $derived(page && page.kind === 'options' ? sectionsOf(page.rows ?? [], page.title) : []);
  // the overview's search looks through every area
  const results = $derived.by((): Section[] => {
    if (!v || !q || page) return [];
    const out: Section[] = [];
    const general = v.general.filter((r) => hit(r.label));
    if (general.length) out.push({ id: 'g', title: t('ingame.general'), rows: general });
    for (const p of v.pages) {
      const rows = (p.rows ?? []).filter((r) => r.kind !== 'heading' && (hit(r.label) || hit(p.title)));
      if (rows.length) out.push({ id: p.id, title: p.title, rows });
    }
    return out;
  });

  // --- key binds ------------------------------------------------------------------------------------------------
  const keyCats = $derived((v?.keys ?? []).map((c, i) => ({ id: `k${i}`, title: c.title, rows: c.rows.filter((r) => !q || hit(r.label) || hit(r.key)) })).filter((c) => c.rows.length));
  const keyTotal = $derived((v?.keys ?? []).reduce((n, c) => n + c.rows.length, 0));
  const clashes = $derived((v?.keys ?? []).reduce((n, c) => n + c.rows.filter((r) => r.conflict).length, 0));
  const anyChanged = $derived((v?.keys ?? []).some((c) => c.rows.some((r) => r.changed)));

  // --- languages ------------------------------------------------------------------------------------------------
  const langs = $derived((v?.languages ?? []).filter((l) => !q || hit(l.name) || hit(l.region) || hit(l.code)));
  const current = $derived(v?.languages.find((l) => l.current));

  // --- sliders keep their own position while dragged (the game's answers come later) ------------------------------
  let drag = $state<{ id: string; v: number } | null>(null);
  let last = 0;
  function slide(r: VanillaRow, x: number) {
    drag = { id: r.id ?? '', v: x };
    const now = performance.now();
    if (now - last > 50) { last = now; send({ t: 'vset', id: r.id ?? '', value: x }); }
  }
  function release(r: VanillaRow, x: number) {
    send({ t: 'vset', id: r.id ?? '', value: x });
    setTimeout(() => { if (drag?.id === r.id) drag = null; }, 400);
  }
  const pos = (r: VanillaRow) => (drag && drag.id === r.id ? drag.v : (r.progress ?? 0));
  const opts = (r: VanillaRow) => (r.values ?? []).map((x, i) => ({ value: String(i), label: x }));
  const seg = (r: VanillaRow) => (r.values?.length ?? 0) <= 3 && (r.values ?? []).every((x) => x.length <= 12);

  // --- "On this page" ----------------------------------------------------------------------------------------------
  let scroller: HTMLElement | undefined = $state();
  let active = $state<string | null>(null);
  const toc = $derived(page?.kind === 'options' ? pageSections : page?.kind === 'keys' ? keyCats : []);
  function measure() {
    if (!scroller) return;
    const top = scroller.getBoundingClientRect().top;
    const tops: SectionTop[] = [];
    for (const s of toc) {
      const el = document.getElementById(`vsec-${s.id}`);
      if (el) tops.push({ id: s.id, top: el.getBoundingClientRect().top - top });
    }
    active = activeSection(tops, { offset: 48, atBottom: scroller.scrollHeight - scroller.clientHeight > 8 && scroller.scrollTop + scroller.clientHeight >= scroller.scrollHeight - 2 });
  }
  let raf = 0;
  const queue = () => { if (!raf) raf = requestAnimationFrame(() => { raf = 0; measure(); }); };
  $effect(() => { void toc; queueMicrotask(queue); });
  function jump(id: string) {
    const el = document.getElementById(`vsec-${id}`);
    if (!el || !scroller) return;
    const calm = globalThis.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    scroller.scrollTo({ top: el.offsetTop - 8, behavior: calm ? 'auto' : 'smooth' });
    active = id;
  }
  function card(p: VanillaPage) {
    if (p.kind === 'link') send({ t: 'vopen', id: p.link ?? '' });
    else go(p.id);
  }
  const meta = (p: VanillaPage) =>
    p.kind === 'options' ? t(count(p) === 1 ? 'ingame.options.one' : 'ingame.options.other', { n: count(p) })
    : p.kind === 'keys' ? t('ingame.keys.count', { n: keyTotal })
    : p.kind === 'language' ? (current ? `${current.name} (${current.region})` : t('ingame.languages.count', { n: v?.languages.length ?? 0 }))
    : p.icon === 'mod' ? t('ingame.byMod') : t('ingame.opensScreen');
</script>

{#snippet row(r: VanillaRow)}
  {#if r.kind === 'link'}
    <button class="set-row link" type="button" disabled={r.active === false} onclick={() => send({ t: 'vopen', id: r.id ?? '' })}>
      <span class="txt"><span class="lbl">{r.label}</span></span>
      {#if r.lock}
        <span class="go">{#if r.active === false}<LockIcon weight="bold" size={14} />{t('ingame.locked')}{:else}<LockOpenIcon weight="bold" size={14} />{t('ingame.lock')}{/if}</span>
      {:else}
        <span class="go">{t('ingame.open')}<ArrowSquareOutIcon weight="bold" size={14} /></span>
      {/if}
    </button>
  {:else if r.kind === 'page'}
    <button class="set-row link" type="button" onclick={() => go(r.page ?? null)}>
      <span class="txt"><span class="lbl">{r.label}</span><span class="hint">{t('ingame.keys.count', { n: keyTotal })}</span></span>
      <span class="go"><CaretRightIcon weight="bold" size={16} /></span>
    </button>
  {:else if r.kind !== 'heading'}
    <div class="set-row" class:off={r.active === false}>
      <span class="txt"><span class="lbl">{r.label}</span></span>
      <div class="ctl">
        {#if r.kind === 'bool'}
          <Toggle checked={!!r.value} label={r.label} disabled={r.active === false} onchange={(on) => send({ t: 'vset', id: r.id ?? '', value: on })} />
        {:else if r.kind === 'slider'}
          <input type="range" min="0" max="1000" step="1" value={pos(r)} disabled={r.active === false} aria-label={r.label}
            oninput={(e) => slide(r, Number(e.currentTarget.value))} onchange={(e) => release(r, Number(e.currentTarget.value))} />
          <output class="mono val">{r.display}</output>
        {:else if r.kind === 'choice'}
          {#if seg(r)}
            <Seg label={r.label} value={String(r.index ?? 0)} idPrefix={'v' + (r.id ?? '')} options={opts(r)} onchange={(x) => send({ t: 'vset', id: r.id ?? '', value: Number(x) })} />
          {:else}
            <div class="sel"><MenuSelect block value={String(r.index ?? 0)} label={r.label} disabled={r.active === false} options={opts(r)} onchange={(x) => send({ t: 'vset', id: r.id ?? '', value: Number(x) })} /></div>
          {/if}
        {/if}
      </div>
    </div>
  {/if}
{/snippet}

{#snippet search(placeholder: string)}
  <label class="search">
    <MagnifyingGlassIcon weight="bold" size={16} />
    <input class="field" type="search" {placeholder} bind:value={query} />
    {#if query}<button class="clear" type="button" aria-label={t('ingame.clear')} onclick={() => (query = '')}><XIcon weight="bold" size={14} /></button>{/if}
  </label>
{/snippet}

<header>
  {#if page}
    <button class="btn ghost icon" type="button" aria-label={t('ingame.back')} onclick={back}><ArrowLeftIcon weight="bold" size={18} /></button>
    {@const Icon = ICON[page.icon] ?? SlidersHorizontal}
    <span class="hicon"><Icon weight="bold" size={20} /></span>
    <div class="htxt"><span class="crumb eyebrow">{title}</span><h1 class="display">{page.title}</h1></div>
  {:else}
    <h1 class="display">{title}</h1>
  {/if}
  <span class="grow"></span>
  {#if page?.kind === 'keys' && anyChanged}
    <button class="btn" type="button" onclick={() => send({ t: 'vresetKeys' })}><ArrowCounterClockwiseIcon weight="bold" size={16} />{t('ingame.keys.resetAll')}</button>
  {/if}
  {@render search(page?.kind === 'language' ? t('ingame.languages.search') : t('ingame.searchOptions'))}
</header>

<div class="body" class:wide={!(toc.length >= 2 && !q)}>
  <div class="scroll" bind:this={scroller} onscroll={queue}>
    {#if !v}
      <!-- skeleton: the overview's shape, until the game has read its options -->
      <div class="cards" aria-hidden="true">{#each Array(9) as _, i (i)}<span class="sk sk-card"></span>{/each}</div>
    {:else if !page}
      {#if q}
        {#if !results.length}<p class="none">{t('ingame.noOptions')}</p>{/if}
        <div class="set-sections">
          {#each results as s (s.id)}
            <section class="set-sec"><h2 class="eyebrow">{s.title}</h2><div class="set-rows">{#each s.rows as r, i (r.id ?? i)}{@render row(r)}{/each}</div></section>
          {/each}
        </div>
      {:else}
        {#if v.general.length}
          <section class="set-sec general"><div class="set-rows">{#each v.general as r, i (r.id ?? i)}{@render row(r)}{/each}</div></section>
        {/if}
        <h2 class="eyebrow areas">{t('ingame.areas')}</h2>
        <ul class="cards">
          {#each v.pages as p (p.id)}
            {@const Icon = ICON[p.icon] ?? SlidersHorizontal}
            <li>
              <button class="tile" class:out={p.kind === 'link'} type="button" onclick={() => card(p)}>
                <span class="ticon"><Icon weight="bold" size={22} /></span>
                <span class="ttxt"><b>{p.title}</b><span class="tmeta">{meta(p)}</span></span>
                <span class="tgo">{#if p.kind === 'link'}<ArrowSquareOutIcon weight="bold" size={16} />{:else}<CaretRightIcon weight="bold" size={16} />{/if}</span>
              </button>
            </li>
          {/each}
        </ul>
      {/if}
    {:else if page.kind === 'options'}
      {#if !pageSections.length}<p class="none">{t('ingame.noOptions')}</p>{/if}
      <div class="set-sections">
        {#each pageSections as s (s.id)}
          <!-- a page with one section needs no heading that repeats the page's title -->
          <section class="set-sec" id="vsec-{s.id}">{#if pageSections.length > 1 || s.title !== page.title}<h2 class="eyebrow">{s.title}</h2>{/if}<div class="set-rows">{#each s.rows as r, i (r.id ?? i)}{@render row(r)}{/each}</div></section>
        {/each}
      </div>
    {:else if page.kind === 'keys'}
      <p class="lead">{t('ingame.keys.hint')}{#if clashes}<span class="warn"><WarningIcon weight="bold" size={14} />{t('ingame.keys.conflicts', { n: clashes })}</span>{/if}</p>
      {#if !keyCats.length}<p class="none">{t('ingame.noOptions')}</p>{/if}
      <div class="set-sections">
        {#each keyCats as c (c.id)}
          <section class="set-sec" id="vsec-{c.id}">
            <h2 class="eyebrow">{c.title}</h2>
            <div class="set-rows">
              {#each c.rows as k (k.id)}
                <div class="set-row">
                  <span class="txt"><span class="lbl">{k.label}</span></span>
                  <div class="ctl">
                    <button class="btn small ghost rs" class:gone={!k.changed} type="button" tabindex={k.changed ? 0 : -1} aria-hidden={!k.changed} aria-label={t('ingame.reset')} onclick={() => send({ t: 'vresetKey', id: k.id })}><ArrowCounterClockwiseIcon weight="bold" size={14} /></button>
                    <button class="kbd" class:listening={k.listening} class:clash={k.conflict} class:unbound={!k.key} type="button" onclick={() => send({ t: 'vlisten', id: k.id })}>
                      {#if k.conflict && !k.listening}<WarningIcon weight="bold" size={13} />{/if}{k.listening ? t('ingame.keys.press') : k.key || t('ingame.keys.none')}
                    </button>
                  </div>
                </div>
              {/each}
            </div>
          </section>
        {/each}
      </div>
    {:else if page.kind === 'language'}
      <div class="langs">
        {#each langs as l (l.code)}
          <button class="lang" class:on={l.current} type="button" aria-pressed={l.current} onclick={() => send({ t: 'vlang', code: l.code })}>
            <span class="lname">{l.name}</span><span class="lregion">{l.region}</span>
          </button>
        {/each}
      </div>
      {#if !langs.length}<p class="none">{t('ingame.noOptions')}</p>{/if}
      {@const extra = sectionsOf(page.rows ?? [], t('ingame.language.options'))}
      {#if extra.length}
        <div class="set-sections after">
          {#each extra as s (s.id)}
            <section class="set-sec"><h2 class="eyebrow">{s.title}</h2><div class="set-rows">{#each s.rows as r, i (r.id ?? i)}{@render row(r)}{/each}</div></section>
          {/each}
        </div>
      {/if}
    {/if}
  </div>
  {#if toc.length >= 2 && !q}
    <nav class="toc" aria-label={t('ingame.onPage')}>
      <span class="eyebrow cap" aria-hidden="true">{t('ingame.onPage')}</span>
      <ul>
        {#each toc as s (s.id)}
          <li><button type="button" class="mono" class:on={active === s.id} aria-current={active === s.id ? 'true' : undefined} onclick={() => jump(s.id)}>{s.title}</button></li>
        {/each}
      </ul>
    </nav>
  {/if}
</div>

<style>
  header { display: flex; align-items: center; gap: 12px; flex: none; min-height: 52px; }
  h1 { font-size: var(--fs-3xl); margin: 0; line-height: 1.05; }
  .htxt { display: grid; gap: 2px; min-width: 0; }
  .htxt h1 { font-size: var(--fs-2xl); }
  .crumb { font-size: 11px; color: var(--paper-mute); }
  .hicon { display: grid; place-items: center; width: 42px; height: 42px; flex: none; color: var(--mango); background: rgba(38, 42, 49, 0.4); border: 1px solid var(--line); }
  .grow { flex: 1; }
  .search { position: relative; display: flex; align-items: center; width: 240px; color: var(--paper-mute); }
  .search :global(svg:first-child) { position: absolute; left: 10px; pointer-events: none; }
  .search .field { width: 100%; padding-left: 32px; padding-right: 30px; }
  .clear { position: absolute; right: 6px; display: grid; place-items: center; width: 22px; height: 22px; color: var(--paper-mute); }
  .clear:hover { color: var(--paper); }

  .body { flex: 1; min-height: 0; display: grid; grid-template-columns: minmax(0, 1fr) 188px; gap: 28px; }
  .body.wide { grid-template-columns: minmax(0, 1fr); }
  .scroll { min-height: 0; overflow: auto; padding: 0 16px 32px 0; scrollbar-gutter: stable; position: relative; }
  .set-sections { gap: 36px; }
  .set-sections.after { margin-top: 32px; }
  .set-sec { display: grid; }
  h2 { padding: 0 0 6px; margin: 0; }
  .set-row { min-height: 52px; }
  .off .lbl { color: var(--paper-mute); }
  .ctl { display: flex; align-items: center; gap: 12px; flex: none; }
  .ctl input[type='range'] { width: 220px; }
  .val { width: 110px; flex: none; text-align: right; color: var(--paper-dim); font-size: var(--fs-sm); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .sel { width: 230px; }
  .link { width: 100%; text-align: left; color: inherit; cursor: pointer; }
  .link:hover .lbl, .link:focus-visible .lbl { color: var(--mango); }
  .link:disabled { opacity: 0.55; }
  .go { display: inline-flex; align-items: center; gap: 6px; color: var(--paper-mute); font-size: var(--fs-sm); }
  .link:hover .go { color: var(--paper); }
  .none, .lead { color: var(--paper-mute); margin: 0 0 18px; }
  .lead { display: flex; align-items: center; gap: 14px; flex-wrap: wrap; font-size: var(--fs-sm); }
  .warn { display: inline-flex; align-items: center; gap: 6px; color: var(--tomato); font-weight: 600; }

  /* overview: the general options, then a card per area */
  .general { margin-bottom: 28px; padding: 4px 18px; background: rgba(17, 19, 22, 0.38); border: 1px solid var(--line); }
  .areas { display: block; padding: 0 0 10px; }
  .cards { list-style: none; margin: 0; padding: 0; display: grid; grid-template-columns: repeat(auto-fill, minmax(250px, 1fr)); gap: 10px; }
  .tile { position: relative; width: 100%; display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 14px; padding: 14px 14px 14px 14px;
    text-align: left; color: inherit; background: rgba(17, 19, 22, 0.38); border: 1px solid var(--line); transition: background var(--dur) var(--ease), border-color var(--dur) var(--ease); }
  .tile:hover, .tile:focus-visible { background: rgba(28, 31, 36, 0.55); border-color: rgba(255, 255, 255, 0.16); }
  .ticon { display: grid; place-items: center; width: 44px; height: 44px; color: var(--mango); background: rgba(38, 42, 49, 0.4); border: 1px solid var(--line); }
  .tile.out .ticon { color: var(--paper-dim); }
  .ttxt { display: grid; gap: 3px; min-width: 0; }
  .ttxt b { font-weight: 600; font-size: var(--fs-lg); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .tmeta { color: var(--paper-mute); font-size: var(--fs-sm); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .tgo { color: var(--paper-mute); transition: color var(--dur) var(--ease), transform var(--dur) var(--ease); }
  .tile:hover .tgo { color: var(--paper); }

  /* key binds */
  .rs.gone { visibility: hidden; }
  .rs { width: 28px; padding: 0; color: var(--paper-mute); }
  .kbd { display: inline-flex; align-items: center; justify-content: center; gap: 6px; min-width: 150px; height: 32px; padding: 0 12px; font: 600 13px var(--font-mono);
    color: var(--paper); background: var(--ink-3); border: 1px solid var(--line); box-shadow: inset 0 -2px 0 var(--line); transition: border-color var(--dur) var(--ease), color var(--dur) var(--ease); }
  .kbd:hover { border-color: var(--paper-mute); }
  .kbd.unbound { color: var(--paper-mute); font-weight: 500; }
  .kbd.clash { color: var(--tomato); border-color: rgba(237, 102, 92, 0.55); }
  .kbd.listening { color: var(--mango); border-color: var(--accent-fill); box-shadow: inset 0 -2px 0 var(--accent-fill); animation: blink 1.2s ease-in-out infinite; }
  @keyframes blink { 50% { opacity: 0.6; } }

  /* languages */
  .langs { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 6px; }
  /* every box the same size: name left, region right, one line each; the current one is marked by its frame and colour */
  .lang { display: flex; align-items: center; gap: 10px; height: 44px; padding: 0 12px; text-align: left; color: inherit;
    background: rgba(17, 19, 22, 0.38); border: 1px solid var(--line); transition: background var(--dur) var(--ease), border-color var(--dur) var(--ease); }
  .lang:hover { background: rgba(28, 31, 36, 0.55); border-color: rgba(255, 255, 255, 0.16); }
  .lang.on { border-color: var(--accent-fill); }
  .lang.on .lname { color: var(--mango); }
  .lname { flex: 1; min-width: 0; font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .lregion { flex: none; max-width: 45%; color: var(--paper-mute); font-size: var(--fs-sm); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }

  .toc { align-self: start; display: grid; gap: 10px; padding-top: 2px; }
  .cap { font-size: 11px; color: var(--paper-mute); }
  .toc ul { list-style: none; margin: 0; padding: 0; display: grid; border-left: 1px solid var(--line); }
  .toc button { position: relative; display: block; width: 100%; text-align: left; padding: 6px 12px; font-size: 12px; letter-spacing: 0.04em; text-transform: uppercase; color: var(--paper-mute); transition: color var(--dur) var(--ease); }
  .toc button:hover, .toc button.on { color: var(--paper); }
  .toc button.on::before { content: ''; position: absolute; left: -2px; top: 4px; bottom: 4px; width: 3px; background: var(--accent-fill); }

  .sk { display: block; background: var(--ink-3); animation: pulse 1.4s ease-in-out infinite; }
  .sk-card { height: 78px; }
  @keyframes pulse { 50% { opacity: 0.5; } }
  @media (prefers-reduced-motion: reduce) { .sk, .kbd.listening { animation: none; } .tile, .tgo { transition: none; } }
  @media (max-width: 900px) { .body { grid-template-columns: minmax(0, 1fr); } .toc { display: none; } }
</style>
