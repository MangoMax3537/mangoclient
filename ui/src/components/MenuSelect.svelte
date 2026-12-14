<script lang="ts" generics="V extends string">
  // THE dropdown: an angular grey button (icon, current label, caret that turns while open) with its own list, so it also works inside
  // dialogs (a <dialog> lives in the top layer, where the shared context menu cannot reach). Keyboard: Enter / Space / ArrowDown open,
  // arrows move, Home / End, Enter picks, Escape / Tab close; type-ahead jumps to the first label with that start.
  import { tick, type Component } from 'svelte';
  import CaretDownIcon from 'phosphor-svelte/lib/CaretDownIcon';

  type Option = { value: V; label: string; icon?: Component<any> }; // eslint-disable-line @typescript-eslint/no-explicit-any
  interface Props {
    value: V;
    options: Option[];
    /** Accessible name (also used when a <label for> points at `id`). */
    label: string;
    onchange: (v: V) => void;
    id?: string;
    disabled?: boolean;
    mono?: boolean;
    /** Stretch to the container's width (form fields). */
    block?: boolean;
  }
  let { value, options, label, onchange, id, disabled = false, mono = false, block = false }: Props = $props();

  let open = $state(false);
  let active = $state(0);
  let btn: HTMLButtonElement | undefined = $state();
  let list: HTMLUListElement | undefined = $state();
  let pos = $state({ left: 0, top: 0, width: 0, up: false });
  const cur = $derived(options.find((o) => o.value === value) ?? options[0]);
  const uid = `ms${Math.random().toString(36).slice(2, 8)}`;
  let buf = ''; let bufTimer: ReturnType<typeof setTimeout> | undefined;

  async function show() {
    if (disabled || !btn) return;
    const r = btn.getBoundingClientRect();
    const vw = window.innerWidth;
    const room = window.innerHeight - r.bottom;
    pos = { left: r.left, top: r.bottom + 4, width: r.width, up: room < 240 && r.top > room };
    if (pos.up) pos.top = r.top - 4;
    active = Math.max(0, options.findIndex((o) => o.value === value));
    open = true;
    await tick();
    // keep the list inside the window: when it would run past the right edge, it ends at the button's right edge instead
    if (list) {
      const w = list.offsetWidth;
      if (pos.left + w > vw - 8) pos.left = Math.max(8, r.right - w);
      // a zoomed page (the in-game menu sets CSS zoom) or a transformed / filtered ancestor moves a fixed element away from where
      // its left/top say: measure where it landed and move it by the difference, in the list's own (zoomed) pixels
      await tick();
      const z = (list as HTMLElement & { currentCSSZoom?: number }).currentCSSZoom || 1;
      const got = list.getBoundingClientRect();
      const wantTop = pos.up ? r.top - 4 - got.height : pos.top;
      if (z !== 1) pos.width = r.width / z;
      if (Math.abs(got.left - pos.left) > 0.5 || Math.abs(got.top - wantTop) > 0.5) {
        pos.left += (pos.left - got.left) / z;
        pos.top += (wantTop - got.top) / z;
      }
    }
    list?.querySelector<HTMLElement>(`[data-i="${active}"]`)?.scrollIntoView({ block: 'nearest' });
    list?.focus({ preventScroll: true });
  }
  function close(focusBack = true) { open = false; if (focusBack) btn?.focus({ preventScroll: true }); }
  function pick(i: number) { const o = options[i]; if (!o) return; close(); if (o.value !== value) onchange(o.value); }
  function move(i: number) {
    active = Math.max(0, Math.min(options.length - 1, i));
    list?.querySelector<HTMLElement>(`[data-i="${active}"]`)?.scrollIntoView({ block: 'nearest' });
  }
  function keyList(e: KeyboardEvent) {
    const k = e.key;
    if (k === 'Escape') { e.preventDefault(); e.stopPropagation(); close(); return; }
    if (k === 'Tab') { close(false); return; }
    if (k === 'ArrowDown') move(active + 1);
    else if (k === 'ArrowUp') move(active - 1);
    else if (k === 'Home') move(0);
    else if (k === 'End') move(options.length - 1);
    else if (k === 'Enter' || k === ' ') pick(active);
    else if (k.length === 1 && !e.ctrlKey && !e.metaKey && !e.altKey) {
      clearTimeout(bufTimer); buf += k.toLowerCase(); bufTimer = setTimeout(() => (buf = ''), 700);
      const i = options.findIndex((o) => o.label.toLowerCase().startsWith(buf));
      if (i >= 0) move(i);
    } else return;
    e.preventDefault(); e.stopPropagation();
  }
  function keyBtn(e: KeyboardEvent) { if (e.key === 'ArrowDown' || e.key === 'ArrowUp') { e.preventDefault(); void show(); } }
  // outside press, resize or a scroll that moves the button closes the list
  $effect(() => {
    if (!open) return;
    const at = btn?.getBoundingClientRect();
    const down = (e: Event) => { const n = e.target as Node; if (!list?.contains(n) && !btn?.contains(n)) close(false); };
    const scroll = (e: Event) => {
      if (list && e.target instanceof Node && list.contains(e.target)) return;
      const now = btn?.getBoundingClientRect();
      if (at && now && Math.abs(now.top - at.top) < 1) return;
      close(false);
    };
    const off = () => close(false);
    document.addEventListener('pointerdown', down, true);
    document.addEventListener('scroll', scroll, true);
    window.addEventListener('resize', off);
    return () => { document.removeEventListener('pointerdown', down, true); document.removeEventListener('scroll', scroll, true); window.removeEventListener('resize', off); };
  });
</script>

<button bind:this={btn} {id} type="button" class="btn ms" class:block class:mono aria-haspopup="listbox" aria-expanded={open} aria-controls={open ? uid : undefined}
  aria-label="{label}: {cur?.label ?? ''}" {disabled} onclick={() => (open ? close() : void show())} onkeydown={keyBtn}>
  {#if cur?.icon}<cur.icon weight="bold" size={16} aria-hidden="true" />{/if}
  <span class="cur">{cur?.label ?? ''}</span>
  <CaretDownIcon class="caret" weight="bold" size={12} aria-hidden="true" />
</button>

{#if open}
  <!-- svelte-ignore a11y_no_noninteractive_element_interactions -->
  <ul bind:this={list} id={uid} class="pop nb" style:--n="8px" role="listbox" tabindex="-1" aria-label={label} aria-activedescendant="{uid}-{active}"
    style:left="{pos.left}px" style:top="{pos.top}px" style:min-width="{pos.width}px" class:up={pos.up} onkeydown={keyList}>
    {#each options as o, i (`${i}:${o.value}`)}
      <li id="{uid}-{i}" data-i={i} role="option" aria-selected={o.value === value} class:act={i === active} class:sel={o.value === value} class:mono
        onpointerenter={() => (active = i)} onclick={() => pick(i)} onkeydown={() => {}}>
        <span class="ic" aria-hidden="true">{#if o.icon}<o.icon weight="bold" size={16} />{/if}</span>
        <span class="lb">{o.label}</span>
      </li>
    {/each}
  </ul>
{/if}

<style>
  .ms { justify-content: flex-start; min-width: 0; max-width: 100%; }
  .ms.block { width: 100%; }
  .ms .cur { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; text-align: left; }
  .ms.mono .cur, li.mono .lb { font-family: var(--font-mono); }
  .pop { position: fixed; z-index: 400; margin: 0; padding: 5px; list-style: none; max-height: min(360px, 50vh); max-width: 360px; overflow-y: auto; outline: none; --fill: var(--ink-2); box-shadow: var(--shadow-float); }
  .pop.up { transform: translateY(-100%); }
  li { display: flex; align-items: center; gap: 10px; height: 32px; padding: 0 10px 0 8px; color: var(--paper); white-space: nowrap; }
  li.act { background: var(--ink-4); }
  li.sel .lb { color: var(--mango); }
  .ic { display: grid; place-items: center; width: 16px; flex: none; color: var(--paper-dim); }
  .lb { flex: 1; overflow: hidden; text-overflow: ellipsis; }
</style>
