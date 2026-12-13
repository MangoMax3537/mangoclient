<script lang="ts">
  import { onMount } from 'svelte';
  import ArrowRightIcon from 'phosphor-svelte/lib/ArrowRightIcon';
  import ArrowLeftIcon from 'phosphor-svelte/lib/ArrowLeftIcon';
  import CheckIcon from 'phosphor-svelte/lib/CheckIcon';
  import Brand from './Brand.svelte';
  import Tile from './Tile.svelte';
  import MicrosoftButton from './MicrosoftButton.svelte';
  import PersistNotice from './PersistNotice.svelte';
  import BgLayer from './BgLayer.svelte';
  import { FULL_BLUR, FULL_DIM } from '../lib/bgMode';
  import type { Key } from '../lib/i18n';
  import { actions, app, errorText, t, ui } from '../lib/stores.svelte';

  const STEPS = ['welcome', 'language', 'account', 'done'] as const;
  let step = $state(0);
  let name = $state('');
  let error = $state('');
  let busy = $state(false);
  let root: HTMLDivElement | undefined = $state();

  const cfg = $derived(app.config);

  onMount(() => { root?.querySelector<HTMLElement>('h1')?.focus(); });
  $effect(() => { void step; queueMicrotask(() => root?.querySelector<HTMLElement>('h1')?.focus()); });

  async function addOffline(e: SubmitEvent) {
    e.preventDefault();
    if (!/^[A-Za-z0-9_]{3,16}$/.test(name)) { error = t('accounts.nameInvalid'); return; }
    busy = true; error = '';
    try { await actions.addOffline(name); name = ''; } catch (err) { error = errorText(err); }
    busy = false;
  }
  let integrate = $state(true);
  async function finish() {
    await actions.setConfig({ firstRunDone: true, ...(app.desktopIntegrationAvailable ? { desktopIntegration: integrate } : {}) });
    // instead of creating an instance here, a short tour points at where everything is (the "+" for the first instance comes first)
    ui.tour = true;
  }
  function next() { step = Math.min(STEPS.length - 1, step + 1); }
</script>

<div class="ob" bind:this={root} role="dialog" aria-modal="true" aria-labelledby="ob-h">
  <!-- the bundled wallpaper under a strong scrim: onboarding is never a flat colour -->
  <div class="bg" aria-hidden="true"><BgLayer res={{ kind: 'plain' }} look={{ dim: FULL_DIM, blur: FULL_BLUR }} full angle={0} instant /></div>
  <div class="card nb" style:--n="20px">
    <ol class="dots" aria-label={t('onb.progress', { n: step + 1, total: STEPS.length })}>
      {#each STEPS as s, i (s)}<li class:on={i === step} class:done={i < step} aria-current={i === step ? 'step' : undefined}><span class="sr-only">{t(`onb.step.${s}` as Key)}</span></li>{/each}
    </ol>

    {#if step === 0}
      <Brand size="lg" />
      <h1 id="ob-h" tabindex="-1">{t('onb.welcome.title')}</h1>
      <p class="lead">{t('onb.welcome.body')}</p>
    {:else if step === 1}
      <h1 id="ob-h" tabindex="-1">{t('onb.language.title')}</h1>
      <div class="langs" role="radiogroup" aria-label={t('settings.language')}>
        {#each ['de', 'en'] as l (l)}
          <button type="button" role="radio" aria-checked={cfg?.language === l} class:on={cfg?.language === l} onclick={() => actions.setConfig({ language: l as 'de' | 'en' })}>
            <b>{t(`settings.language.${l}` as Key)}</b>
            {#if cfg?.language === l}<CheckIcon weight="bold" size={18} aria-hidden="true" />{/if}
          </button>
        {/each}
      </div>
    {:else if step === 2}
      <h1 id="ob-h" tabindex="-1">{t('onb.account.title')}</h1>
      <p class="lead">{t('onb.account.body')}</p>
      <MicrosoftButton />
      <PersistNotice />
      <form onsubmit={addOffline}>
        <label for="ob-name" class="eyebrow">{t('accounts.addOffline')}</label>
        <div class="row">
          <input id="ob-name" class="field" bind:value={name} maxlength="16" autocomplete="off" placeholder={t('accounts.offlineName')} aria-invalid={!!error} aria-describedby={error ? 'ob-err' : undefined} />
          <button class="btn" type="submit" disabled={busy}>{t('accounts.add')}</button>
        </div>
      </form>
      {#if error}<div id="ob-err" class="err" role="alert">{error}</div>{/if}
      {#if app.accounts.length}
        <ul class="accs" aria-label={t('accounts.title')}>
          {#each app.accounts as a (a.uuid)}<li><Tile kind="account" id={a.uuid} src={a.headUrl} size={28} radius={4} /><b>{a.name}</b><span class="hint">{a.type === 'microsoft' ? t('accounts.msa') : t('accounts.offline')}</span></li>{/each}
        </ul>
      {/if}
    {:else}
      <Brand />
      <h1 id="ob-h" tabindex="-1">{t('onb.done.title')}</h1>
      <p class="lead">{t('onb.done.body')}</p>
      <dl class="sum">
        <dt>{t('settings.language')}</dt><dd>{t(`settings.language.${cfg?.language ?? 'de'}` as Key)}</dd>
        <dt>{t('accounts.title')}</dt><dd>{app.accounts.length ? app.accounts.map((a) => a.name).join(', ') : t('onb.done.noAccount')}</dd>
      </dl>
      {#if app.desktopIntegrationAvailable}
        <!-- Linux AppImage only: on by default, applied with the finish -->
        <label class="integrate">
          <input type="checkbox" bind:checked={integrate} />
          <span><b>{t('settings.desktopIntegration')}</b><span class="hint">{t('settings.desktopIntegrationHint')}</span></span>
        </label>
      {/if}
    {/if}

    <div class="nav">
      {#if step > 0 && step < STEPS.length - 1}<button class="btn ghost" type="button" onclick={() => (step -= 1)}><ArrowLeftIcon weight="bold" size={14} aria-hidden="true" />{t('new.back')}</button>{:else}<span></span>{/if}
      {#if step < STEPS.length - 1}
        <button class="btn accent" type="button" onclick={next}>{step === 0 ? t('onb.start') : step === 2 && !app.accounts.length ? t('onb.skip') : t('new.next')}<ArrowRightIcon weight="bold" size={14} aria-hidden="true" /></button>
      {:else}
        <button class="btn accent" type="button" onclick={finish}>{t('onb.finish')}</button>
      {/if}
    </div>
  </div>
</div>

<style>
  /* below the title bar: the window can still be dragged, minimized and closed during the setup */
  .ob { position: absolute; inset: 36px 0 0; z-index: 60; display: grid; place-items: center; overflow: auto; }
  .bg { position: absolute; inset: 0; }
  .card { position: relative; width: min(540px, calc(100% - 48px)); display: grid; gap: 14px; padding: 29px 33px; margin: 24px; justify-self: start; margin-left: clamp(24px, 12vw, 160px); }
  h1 { font-size: var(--fs-3xl); font-weight: 800; letter-spacing: -0.03em; line-height: 0.98; }
  h1:focus { outline: none; }
  .lead { margin: 0; color: var(--paper-dim); font-size: 15px; }
  .integrate { display: flex; align-items: flex-start; gap: 10px; cursor: pointer; }
  .integrate input { margin-top: 3px; accent-color: var(--accent-fill); width: 16px; height: 16px; flex: none; }
  .integrate > span { display: grid; gap: 2px; }
  .integrate .hint { color: var(--paper-mute); font-size: var(--fs-sm); }
  .dots { display: flex; gap: 6px; list-style: none; margin: 0; padding: 0; }
  .dots li { width: 28px; height: 4px; background: var(--ink-4); }
  .dots li.done { background: var(--paper-mute); }
  .dots li.on { background: var(--mango); }
  .langs { display: grid; gap: 8px; }
  .langs button { display: flex; justify-content: space-between; align-items: center; padding: 14px 16px; border: 1px solid var(--line); background: var(--ink-1); font-size: 16px; }
  .langs button:hover { background: var(--ink-3); }
  .langs button.on { border-color: var(--mango); color: var(--mango); }
  form { display: grid; gap: 6px; }
  .row { display: flex; gap: 8px; }
  .row .field { flex: 1; }
  .accs { list-style: none; margin: 0; padding: 0; display: grid; gap: 6px; }
  .accs li { display: flex; align-items: center; gap: 10px; }
  .sum { display: grid; grid-template-columns: auto 1fr; gap: 6px 16px; margin: 0; }
  dt { color: var(--paper-mute); }
  dd { margin: 0; }
  .nav { display: flex; justify-content: space-between; align-items: center; margin-top: 6px; }
</style>
