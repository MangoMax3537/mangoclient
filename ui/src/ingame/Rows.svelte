<script lang="ts">
  // Settings as the launcher shows them: groups with an eyebrow heading, one hairline between rows, the label on the left and the
  // launcher's own control on the right (Toggle, Seg, MenuSelect, a range). Every change goes straight to the game.
  import ArrowCounterClockwiseIcon from 'phosphor-svelte/lib/ArrowCounterClockwiseIcon';
  import Toggle from '../components/Toggle.svelte';
  import Seg from '../components/Seg.svelte';
  import MenuSelect from '../components/MenuSelect.svelte';
  import { translate } from '../lib/i18n';
  import { send, type OptionView } from './bridge.svelte';

  let { options, lang }: { options: OptionView[]; lang: 'de' | 'en' } = $props();
  const t = (k: string) => translate(lang, k);

  // group the rows: a section option starts a new group
  const groups = $derived.by(() => {
    const out: { title: string; rows: OptionView[] }[] = [];
    for (const o of options) {
      if (o.kind === 'section') out.push({ title: o.label, rows: [] });
      else {
        if (!out.length) out.push({ title: '', rows: [] });
        out[out.length - 1].rows.push(o);
      }
    }
    return out.filter((g) => g.rows.length);
  });

  const PRESETS = ['#FFFFFF', '#FFAD32', '#86B86B', '#7FA9C4', '#ED665C', '#C77DFF', '#F2E14C', '#9A978E'];
  let colourOpen = $state<string | null>(null);
  const hex = (argb: number) => '#' + ((argb >>> 0) & 0xffffff).toString(16).padStart(6, '0').toUpperCase();
  const argb = (h: string, old: number) => (((old >>> 24) & 0xff) << 24 | parseInt(h.slice(1), 16)) >>> 0;

  // A range keeps its own value while it is dragged (the game's answers arrive later and must not pull the handle back), sends
  // at most every 50 ms, and the final value on release.
  let drag = $state<{ id: string; v: number } | null>(null);
  let last = 0;
  function range(o: OptionView, v: number) {
    drag = { id: o.id, v };
    const now = performance.now();
    if (now - last > 50) { last = now; send({ t: 'set', id: o.id, value: v }); }
  }
  function release(o: OptionView, v: number) {
    send({ t: 'set', id: o.id, value: v });
    // hold the dragged value a moment, until the game's state with it has come back
    setTimeout(() => { if (drag?.id === o.id) drag = null; }, 400);
  }
  const shown = (o: OptionView): number => (drag?.id === o.id ? drag.v : (o.value as number));
  const label = (o: OptionView): string => {
    const text = o.display ?? `${o.value}${o.suffix ?? ''}`;
    return drag?.id === o.id ? text.replace(/^-?[0-9.,]+/, String(drag.v)) : text;
  };
</script>

<div class="set-sections">
  {#each groups as g, gi (gi)}
    <section class="set-sec">
      {#if g.title}<h2 class="eyebrow">{g.title}</h2>{/if}
      <div class="set-rows">
        {#each g.rows as o (o.id)}
          <div class="set-row">
            <span class="txt"><span class="lbl">{o.label}</span></span>
            <div class="ctl">
              {#if o.kind !== 'readout'}
                <!-- the reset slot is always there (empty when nothing changed), so the controls never move -->
                <button class="btn small ghost rs" class:gone={!o.changed} type="button" tabindex={o.changed ? 0 : -1} aria-hidden={!o.changed} aria-label={t('ingame.reset')} onclick={() => send({ t: 'resetOption', id: o.id })}><ArrowCounterClockwiseIcon weight="bold" size={14} /></button>
              {/if}
              {#if o.kind === 'bool'}
                <Toggle checked={!!o.value} label={o.label} onchange={(on) => send({ t: 'set', id: o.id, value: on })} />
              {:else if o.kind === 'range'}
                <input type="range" min={o.min} max={o.max} step={o.step ?? 1} value={shown(o)}
                  oninput={(e) => range(o, Number(e.currentTarget.value))} onchange={(e) => release(o, Number(e.currentTarget.value))} />
                <output class="mono val">{label(o)}</output>
              {:else if o.kind === 'choice' && o.values}
                {#if o.values.length <= 3}
                  <Seg label={o.label} value={String(o.value)} idPrefix={'c' + o.id.replace(/\W/g, '')}
                    options={o.values.map((v, i) => ({ value: String(i), label: v }))} onchange={(v) => send({ t: 'set', id: o.id, value: Number(v) })} />
                {:else}
                  <div class="sel"><MenuSelect block value={String(o.value)} label={o.label}
                    options={o.values.map((v, i) => ({ value: String(i), label: v }))} onchange={(v) => send({ t: 'set', id: o.id, value: Number(v) })} /></div>
                {/if}
              {:else if o.kind === 'colour'}
                <div class="colour">
                  <span class="mono val">{hex(o.value as number)}</span>
                  <button class="swatch" type="button" aria-label={o.label} style:background={hex(o.value as number)} onclick={() => (colourOpen = colourOpen === o.id ? null : o.id)}></button>
                  {#if colourOpen === o.id}
                    <div class="pop nb cpop" style:--n="8px">
                      <div class="presets">
                        {#each PRESETS as p (p)}
                          <button class="sw" type="button" aria-label={p} class:on={hex(o.value as number) === p} style:background={p} onclick={() => send({ t: 'set', id: o.id, value: argb(p, o.value as number) })}></button>
                        {/each}
                      </div>
                      <input class="field mono" type="text" maxlength="7" value={hex(o.value as number)}
                        onchange={(e) => { const v = e.currentTarget.value.trim(); if (/^#[0-9a-fA-F]{6}$/.test(v)) send({ t: 'set', id: o.id, value: argb(v.toUpperCase(), o.value as number) }); }} />
                    </div>
                  {/if}
                </div>
              {:else if o.kind === 'key'}
                <button class="btn key" class:listening={o.listening} type="button" onclick={() => send({ t: 'listen', id: o.id })}>{o.listening ? t('ingame.pressKey') : o.display}</button>
              {:else if o.kind === 'readout'}
                <span class="val">{o.display}</span>
              {/if}
            </div>
          </div>
        {/each}
      </div>
    </section>
  {/each}
</div>

<style>
  .set-sections { gap: 36px; }
  .set-sec { display: grid; }
  h2 { padding: 0 0 6px; }
  .ctl { display: flex; align-items: center; gap: 10px; flex: none; }
  .ctl input[type='range'] { width: 220px; }
  /* one fixed column for the value, so every slider starts and ends in the same place */
  .val { width: 96px; flex: none; text-align: right; color: var(--paper-dim); font-size: var(--fs-sm); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .rs.gone { visibility: hidden; }
  .rs { width: 28px; padding: 0; color: var(--paper-mute); }
  .sel { width: 220px; }
  .key { min-width: 120px; font-family: var(--font-mono); }
  .key.listening { border-color: var(--accent-fill); color: var(--mango); }
  .colour { position: relative; display: flex; align-items: center; gap: 10px; }
  .swatch { width: 44px; height: 28px; border: 1px solid var(--line); }
  .cpop { position: absolute; right: 0; top: 36px; z-index: 20; display: grid; gap: 10px; padding: 12px; --fill: var(--ink-2); width: 220px; }
  .presets { display: grid; grid-template-columns: repeat(4, 1fr); gap: 6px; }
  .sw { height: 32px; border: 2px solid transparent; }
  .sw.on { border-color: var(--paper); }
</style>
