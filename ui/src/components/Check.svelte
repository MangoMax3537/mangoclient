<script lang="ts">
  // The one checkbox: a square box in the launcher's angular style, a Phosphor check (or a minus for "some") inside. The real checkbox fills the
  // box (opacity 0), so click, Space and focus all work natively.
  import CheckIcon from 'phosphor-svelte/lib/CheckIcon';
  import MinusIcon from 'phosphor-svelte/lib/MinusIcon';
  interface Props {
    checked: boolean;
    /** Some but not all of a group: shown as a minus. */
    indeterminate?: boolean;
    label: string;
    disabled?: boolean;
    onchange: (on: boolean) => void;
  }
  let { checked, indeterminate = false, label, disabled = false, onchange }: Props = $props();
  let input: HTMLInputElement | undefined = $state();
  $effect(() => { if (input) input.indeterminate = indeterminate; });
</script>

<span class="ck" class:on={checked || indeterminate}>
  <input bind:this={input} type="checkbox" {checked} {disabled} aria-label={label} onchange={(e) => onchange(e.currentTarget.checked)} />
  <span class="box" aria-hidden="true">
    {#if indeterminate}<MinusIcon weight="bold" size={14} />{:else if checked}<CheckIcon weight="bold" size={14} />{/if}
  </span>
</span>

<style>
  .ck { position: relative; display: inline-block; width: 18px; height: 18px; flex: none; }
  input { position: absolute; inset: 0; width: 100%; height: 100%; margin: 0; opacity: 0; z-index: 1; appearance: none; }
  .box { position: absolute; inset: 0; display: grid; place-items: center; border: 1px solid var(--line); background: var(--ink-3); color: var(--on-fill); pointer-events: none; transition: background var(--dur) var(--ease), border-color var(--dur) var(--ease); }
  input:hover:not(:disabled) + .box { border-color: var(--paper-mute); }
  .on .box { background: var(--accent-fill); border-color: var(--accent-fill); }
  input:focus-visible + .box { outline: 2px solid var(--focus); outline-offset: 2px; }
  input:disabled + .box { opacity: 0.5; }
</style>
